"""MAXRubika adapter used by the Android application."""

import asyncio
import json
import os
import threading
import time

from maxrubika import Shad

FEATURES = ("tired", "present", "poll", "alert")
DEFAULT_SETTINGS = {"tired": True, "present": True, "poll": True, "alert": False}
AUTO_REPLIES = {
    "حاضر": ("present", "سلام [ F ] ، حاضر", 3 * 3600),
    "خسته نباشید": ("tired", "خسته نباشید!", 4 * 3600),
}

_loop = None
_loop_thread = None
_loop_guard = threading.Lock()
_client = None
_login_result = None
_login_phone = None
_listener_task = None
_event_lock = None
_settings = dict(DEFAULT_SETTINGS)
_events = []
_processed_polls = set()
_processed_messages = set()
_reply_cooldowns = {}
_group_count = 0
_activity_count = 0
_me = {}
_full_name = ""
_session_dir = None
_connected = False


def _record(text):
    _events.append({"at": time.strftime("%H:%M:%S"), "text": text})
    del _events[:-150]


def _ensure_loop():
    global _loop, _loop_thread
    with _loop_guard:
        if _loop is not None and _loop.is_running():
            return
        _loop = asyncio.new_event_loop()

        def run_loop():
            asyncio.set_event_loop(_loop)
            _loop.run_forever()

        _loop_thread = threading.Thread(target=run_loop, name="shadnex-asyncio", daemon=True)
        _loop_thread.start()


def _submit(coroutine):
    _ensure_loop()
    return asyncio.run_coroutine_threadsafe(coroutine, _loop).result(timeout=90)


def _new_client(session=None):
    return Shad(
        string_session=session,
        platform="shad_web",
        api_version=6,
        show_welcome=False,
        login_mode="manual",
        as_dict=True,
        max_retries=3,
    )


def _safe_error(error):
    name = type(error).__name__
    if name in ("TimeoutError", "ClientConnectorError", "ConnectionError", "OSError"):
        return "ارتباط اینترنت برقرار نشد. اتصال را بررسی و دوباره تلاش کنید."
    if name in ("InvalidInput", "AuthError", "InvalidAccess"):
        return "اطلاعات ورود پذیرفته نشد. شماره، کد یا رمز را بررسی کنید."
    return "درخواست انجام نشد. لطفاً کمی بعد دوباره تلاش کنید."


async def _request_login(phone, password):
    global _client, _login_result, _login_phone
    try:
        if _client is None:
            _client = _new_client()
            _record("در حال اتصال به شاد برای ورود امن")
        result = await _client.request_login(
            phone_number=phone,
            password=password if password else None,
        )
        status = str(result.status or "")
        _login_phone = result.phone_number
        if status == "SendPassKey":
            _login_result = None
            _record("حساب به رمز دومرحله‌ای نیاز دارد")
            return {
                "ok": True,
                "needs_password": True,
                "hint": str(getattr(result, "hint_pass_key", "") or ""),
            }
        if not result.phone_code_hash:
            _login_result = None
            _record("پاسخ درخواست ورود معتبر نبود")
            return {"ok": False, "error": "ارسال کد تأیید موفق نبود. دوباره تلاش کنید."}
        _login_result = result
        _record("درخواست کد تأیید با موفقیت ارسال شد")
        return {"ok": True, "needs_password": False, "send_type": str(result.send_type or "")}
    except Exception as error:
        _login_result = None
        _record(_safe_error(error))
        return {"ok": False, "error": _safe_error(error)}


async def _verify_code(code):
    global _client, _login_result, _listener_task, _connected, _me
    if _client is None or _login_result is None:
        return {"ok": False, "error": "ابتدا شماره تلفن و درخواست کد را تکمیل کنید."}
    login_client = _client
    try:
        result = await login_client.verify_login(code, login_result=_login_result)
        status = str(getattr(result, "status", "") or "")
        if status != "OK" and result is not login_client:
            descriptions = {
                "CodeIsInvalid": "کد واردشده اشتباه است.",
                "CodeIsExpired": "کد تأیید منقضی شده است. دوباره کد بگیرید.",
                "SendPassKey": "برای این حساب رمز دومرحله‌ای لازم است.",
            }
            message = descriptions.get(status, "ورود تأیید نشد. اطلاعات را بررسی کنید.")
            _record("ورود تأیید نشد: " + (status or "پاسخ نامشخص"))
            return {"ok": False, "error": message, "status": status}

        _record("احراز هویت واقعی موفق بود")
        session_path = login_client.session_path
        normal_client = Shad(
            session=session_path,
            platform="shad_web",
            api_version=6,
            show_welcome=False,
            as_dict=True,
            max_retries=3,
        )
        await normal_client.start()
        session_string = await normal_client.get_string_session()

        runtime_client = _new_client(session_string)
        _install_handler(runtime_client, _full_name)
        await runtime_client.start()
        _me = await _read_me(runtime_client)
        try:
            await _refresh_groups(runtime_client)
        except Exception as error:
            _record("شناسایی گروه‌ها ناموفق بود: " + type(error).__name__)

        await normal_client.close()
        await login_client.close()
        for client in (normal_client, login_client):
            session = getattr(client, "session", None)
            if session is not None:
                session.close()
        if session_path:
            for suffix in (".maxrubika", ".max"):
                path = session_path + suffix
                if os.path.isfile(path):
                    os.remove(path)

        _client = runtime_client
        _login_result = None
        _connected = True
        _listener_task = asyncio.create_task(runtime_client.run())
        _listener_task.add_done_callback(_listener_finished)
        _record("شنوندهٔ رویدادهای گروه شروع شد")
        return {
            "ok": True,
            "session": session_string,
            "phone": _login_phone or "",
            "username": str(_me.get("username") or _me.get("user_name") or ""),
        }
    except Exception as error:
        _record(_safe_error(error))
        return {"ok": False, "error": _safe_error(error)}


async def _read_me(client):
    try:
        value = await client.get_me()
        if hasattr(value, "to_dict"):
            value = value.to_dict()
        if isinstance(value, dict):
            user = value.get("user") or value.get("user_info") or value
            return user if isinstance(user, dict) else {}
    except Exception as error:
        _record("دریافت جزئیات حساب ناموفق بود: " + _safe_error(error))
    return {}


async def _refresh_groups(client):
    global _group_count
    chats_value = await client.get_chats(all_pages=True)
    if hasattr(chats_value, "to_dict"):
        chats_value = chats_value.to_dict()
    chats = chats_value.get("chats", []) if isinstance(chats_value, dict) else []
    groups = {
        str(chat.get("object_guid", ""))
        for chat in chats
        if isinstance(chat, dict) and str(chat.get("object_guid", "")).startswith("g0")
    }
    _group_count = len(groups)
    _record("شناسایی گروه‌ها تکمیل شد: " + str(_group_count))


def _listener_finished(task):
    global _connected
    if task.cancelled():
        _connected = False
        return
    error = task.exception()
    if error is not None:
        _connected = False
        _record("اتصال رویدادها قطع شد: " + type(error).__name__)
    else:
        _connected = False
        _record("شنوندهٔ رویدادها متوقف شد")


def _install_handler(client, name):
    global _event_lock
    _event_lock = asyncio.Lock()

    @client.on_new_message()
    async def message_handler(event):
        global _activity_count
        raw = event.original_data
        if not isinstance(raw, dict) or raw.get("action") != "New":
            return
        chat = raw.get("object_guid", "")
        message = raw.get("message")
        if not chat.startswith("g0") or not isinstance(message, dict):
            return
        _activity_count += 1
        _record("فعالیت جدید در گروه شناسایی شد")
        kind = message.get("type")
        message_id = str(message.get("message_id") or raw.get("message_id") or "")

        try:
            if kind in ("Poll", "Poll2"):
                if not _settings["poll"]:
                    return
                poll = message.get("poll") or {}
                poll_id = poll.get("poll_id")
                if not poll_id or not poll.get("options"):
                    return
                async with _event_lock:
                    if poll_id in _processed_polls:
                        return
                    _processed_polls.add(poll_id)
                    status = await client.get_poll_status(poll_id)
                    if hasattr(status, "to_dict"):
                        status = status.to_dict()
                    poll_status = status.get("poll_status", {}) if isinstance(status, dict) else {}
                    if poll_status.get("selection_index") != -1:
                        return
                    await client.vote_poll(poll_id=poll_id, selection_index=0)
                    _record("نظرسنجی جدید پردازش شد")
                return

            if kind != "Text" or getattr(event, "is_me", False):
                return
            if message.get("author_object_guid") == getattr(client, "guid", None):
                return
            text = message.get("text") or ""
            async with _event_lock:
                if message_id and message_id in _processed_messages:
                    return
                for keyword, (feature, response, cooldown) in AUTO_REPLIES.items():
                    if keyword not in text or not _settings[feature]:
                        continue
                    key = (chat, keyword)
                    last = _reply_cooldowns.get(key)
                    if last is not None and time.monotonic() - last < cooldown:
                        continue
                    await client.send_message(
                        chat=chat,
                        text=response.replace("[ F ]", name),
                        reply_to_message_id=message_id or None,
                    )
                    _reply_cooldowns[key] = time.monotonic()
                    if message_id:
                        _processed_messages.add(message_id)
                    _record("پاسخ خودکار مرتبط ارسال شد")
                    break
        except Exception as error:
            _record("پردازش رویداد گروه ناموفق بود: " + _safe_error(error))


async def _start_bot(session, name, settings):
    global _client, _listener_task, _connected, _full_name, _settings, _me
    _settings = {key: bool(settings.get(key, DEFAULT_SETTINGS[key])) for key in FEATURES}
    _full_name = name or ""
    if _client is not None and _listener_task is not None and not _listener_task.done():
        return {"ok": True}
    try:
        _client = _new_client(session)
        _install_handler(_client, _full_name)
        await _client.start()
        _me = await _read_me(_client)
        await _refresh_groups(_client)
        _listener_task = asyncio.create_task(_client.run())
        _listener_task.add_done_callback(_listener_finished)
        _connected = True
        _record("اتصال حساب و نشست ذخیره‌شده برقرار شد")
        return {"ok": True}
    except Exception as error:
        _connected = False
        _record("اتصال حساب برقرار نشد: " + _safe_error(error))
        return {"ok": False, "error": _safe_error(error)}


async def _stop():
    global _client, _listener_task, _connected, _login_result
    if _listener_task is not None:
        _listener_task.cancel()
        _listener_task = None
    if _client is not None:
        try:
            await _client.close()
        except Exception as error:
            _record("خطا هنگام بستن اتصال: " + type(error).__name__)
    _client = None
    _login_result = None
    _connected = False
    _record("اتصال حساب متوقف شد")


def initialize(session_dir):
    global _session_dir
    _session_dir = session_dir
    os.makedirs(session_dir, exist_ok=True)
    os.chdir(session_dir)
    return True


def request_login(phone, password=""):
    _record("درخواست ورود به حساب")
    return json.dumps(_submit(_request_login(phone, password)), ensure_ascii=False)


def verify_code(code):
    result = _submit(_verify_code(code))
    return json.dumps(result, ensure_ascii=False)


def start_bot(session, name, settings_json):
    settings = json.loads(settings_json)
    result = _submit(_start_bot(session, name, settings))
    return json.dumps(result, ensure_ascii=False)


def update_setting(key, enabled):
    if key not in FEATURES:
        raise ValueError("Unknown setting")
    _settings[key] = bool(enabled)
    labels = {
        "tired": "پاسخ خسته‌نباشید",
        "present": "اعلام حضور متنی",
        "poll": "پردازش نظرسنجی",
        "alert": "هشدار صوتی گروه",
    }
    _record(("قابلیت فعال شد: " if enabled else "قابلیت غیرفعال شد: ") + labels[key])
    return True


def status():
    return json.dumps({
        "connected": _connected,
        "group_count": _group_count,
        "activity_count": _activity_count,
        "settings": _settings,
        "events": list(_events),
        "username": str(_me.get("username") or _me.get("user_name") or ""),
    }, ensure_ascii=False)


def stop():
    _submit(_stop())
    return True


def set_name(name):
    global _full_name
    _full_name = name
    return True


def set_settings(settings_json):
    global _settings
    values = json.loads(settings_json)
    _settings = {key: bool(values.get(key, DEFAULT_SETTINGS[key])) for key in FEATURES}
    return True
