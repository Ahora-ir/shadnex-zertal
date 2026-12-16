#!/usr/bin/env python3
# SHADNEX | Shad self tool

import asyncio
import json
import os
import shutil
import sys
import textwrap
import threading
import time
from pathlib import Path

from maxrubika import Shad

BASE = Path(__file__).resolve().parent
PROFILE_FILE = BASE / "profile.json"
SETTINGS_FILE = BASE / "settings.json"
SESSION_NAME = "ahura_listener"
AUTO_VOTE_INDEX = 0

GREEN = "\033[38;2;8;174;82m"
GOLD = "\033[1;38;2;255;196;0m"
YELLOW = "\033[93m"
RED = "\033[91m"
WHITE = "\033[97m"
RESET = "\033[0m"

FEATURES = {
    "A": ("tired", "Reply to 'khaste nabashid'"),
    "B": ("present", "Attendance (text)"),
    "C": ("poll", "Attendance (poll)"),
}

AUTO_REPLIES = {
    "حاضر": {"feature": "present", "response": "سلام [ F ] ، حاضر", "cooldown": 3 * 3600},
    "خسته نباشید": {"feature": "tired", "response": "خسته نباشید!", "cooldown": 4 * 3600},
}

settings = {"tired": True, "present": True, "poll": True}
processed_polls = set()
processed_messages = set()
reply_cooldowns = {}


# ---------- Logo ----------

BANNER = [
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀▀▀▀▀▀\x1b[48;2;255;255;255m▀▀\x1b[38;2;255;255;255m▀▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀▀▀▀▀▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀▀▀▀▀▀\x1b[38;2;255;255;255m\x1b[48;2;255;255;255m▀▀▀▀▀▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀▀▀▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀▀▀▀▀▀\x1b[38;2;255;255;255m\x1b[48;2;255;255;255m▀▀▀▀▀\x1b[48;2;8;174;82m▀\x1b[38;2;8;174;82m▀▀▀▀▀▀▀▀▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀\x1b[48;2;255;255;255m▀▀▀▀\x1b[48;2;8;174;82m▀▀\x1b[38;2;255;255;255m▀▀▀\x1b[38;2;8;174;82m▀▀▀\x1b[48;2;255;255;255m▀▀▀▀\x1b[48;2;8;174;82m▀▀▀▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀\x1b[38;2;255;255;255m\x1b[48;2;255;255;255m▀▀▀▀▀▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀\x1b[38;2;255;255;255m\x1b[48;2;255;255;255m▀▀▀▀▀▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀\x1b[38;2;255;255;255m\x1b[48;2;255;255;255m▀▀▀▀▀▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀\x1b[38;2;255;255;255m\x1b[48;2;255;255;255m▀▀▀▀▀▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀\x1b[38;2;255;196;0m\x1b[48;2;255;196;0m▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀\x1b[38;2;255;255;255m▀▀▀▀\x1b[38;2;8;174;82m▀▀\x1b[48;2;255;196;0m▀\x1b[38;2;255;196;0m▀▀\x1b[38;2;8;174;82m▀\x1b[48;2;8;174;82m▀▀\x1b[38;2;255;255;255m▀▀▀▀\x1b[38;2;8;174;82m▀\x1b[48;2;255;196;0m▀\x1b[38;2;255;196;0m▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀\x1b[38;2;255;196;0m\x1b[48;2;255;196;0m▀▀\x1b[38;2;8;174;82m▀\x1b[48;2;8;174;82m▀▀▀▀\x1b[48;2;255;196;0m▀\x1b[38;2;255;196;0m▀▀▀▀▀▀\x1b[38;2;8;174;82m▀\x1b[48;2;8;174;82m▀▀▀\x1b[48;2;255;196;0m▀\x1b[38;2;255;196;0m▀▀▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀\x1b[38;2;255;196;0m\x1b[48;2;255;196;0m▀▀▀▀\x1b[38;2;8;174;82m▀▀\x1b[38;2;255;196;0m▀▀▀▀▀▀▀▀▀▀\x1b[38;2;8;174;82m▀▀\x1b[38;2;255;196;0m▀▀▀▀\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀\x1b[38;2;255;196;0m▀\x1b[48;2;255;196;0m▀▀▀▀▀▀▀▀\x1b[48;2;8;174;82m▀\x1b[38;2;8;174;82m▀▀\x1b[38;2;255;196;0m▀\x1b[48;2;255;196;0m▀▀▀▀▀▀▀▀\x1b[48;2;8;174;82m▀\x1b[38;2;8;174;82m▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀\x1b[38;2;255;196;0m▀\x1b[48;2;255;196;0m▀▀▀▀\x1b[48;2;8;174;82m▀\x1b[38;2;8;174;82m▀▀▀▀▀▀\x1b[38;2;255;196;0m▀\x1b[48;2;255;196;0m▀▀▀▀\x1b[48;2;8;174;82m▀\x1b[38;2;8;174;82m▀▀▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀▀▀\x1b[38;2;255;196;0m▀\x1b[38;2;8;174;82m▀▀▀▀▀▀▀▀▀▀\x1b[38;2;255;196;0m▀\x1b[38;2;8;174;82m▀▀▀▀▀▀▀▀\x1b[0m',
    '\x1b[38;2;8;174;82m\x1b[48;2;8;174;82m▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀▀\x1b[0m',
]

TITLE = [
    "█████ █   █  ███  ████  █   █ █████ █   █",
    "█     █   █ █   █ █   █ ██  █ █     █   █",
    "█     █   █ █   █ █   █ █ █ █ █      █ █ ",
    "████  █████ █████ █   █ █ █ █ ████    █  ",
    "    █ █   █ █   █ █   █ █  ██ █      █ █ ",
    "    █ █   █ █   █ █   █ █   █ █     █   █",
    "████  █   █ █   █ ████  █   █ █████ █   █",
]

DETAILS = [
    "- GitHub : @ahora-ir",
    "- Telegram : @Zertal_ir",
    "- V.1.0.1",
]


def show_logo():
    clear()
    logo_width = 28
    title_width = max(len(line) for line in TITLE)
    rows = TITLE + ["—" * title_width] + DETAILS
    columns = shutil.get_terminal_size((80, 24)).columns
    needed = logo_width + 2 + title_width

    if columns >= needed:  # wide screen: logo | title
        indent = " " * ((columns - needed) // 2)
        for i in range(max(len(BANNER), len(rows))):
            left = BANNER[i] + RESET if i < len(BANNER) else " " * logo_width
            right = rows[i] if i < len(rows) else ""
            print(indent + left + WHITE + "| " + right + RESET)
    else:  # phone screen: logo on top, title below
        for line in BANNER:
            print(line + RESET)
        for line in rows:
            print(WHITE + line[:columns] + RESET)
    print()


# ---------- UI helpers ----------

def clear():
    os.system("cls" if os.name == "nt" else "clear")


def typewrite(text, color=WHITE, delay=0.04):
    for char in text:
        sys.stdout.write(color + char + RESET)
        sys.stdout.flush()
        time.sleep(delay)


def progress_bar(label, seconds, width=22):
    steps = 50
    print(WHITE + label + RESET)
    for i in range(steps + 1):
        filled = width * i // steps
        bar = "█" * filled + "░" * (width - filled)
        sys.stdout.write(f"\r{GREEN}[{bar}] {i * 100 // steps:3d}%{RESET}")
        sys.stdout.flush()
        if i < steps:
            time.sleep(seconds / steps)
    print()


def ask_yes_no(prompt="[Y/N]: "):
    while True:
        answer = input(YELLOW + prompt + RESET).strip().upper()
        if answer in ("Y", "N"):
            return answer == "Y"
        print(RED + "Please type Y or N." + RESET)


def countdown(start=10):
    for n in range(start, -1, -1):
        color = GREEN if n > 7 else YELLOW if n > 4 else RED
        sys.stdout.write(f"\r{color}>>> {n:2d} <<<{RESET}")
        sys.stdout.flush()
        time.sleep(1)
    print()


# ---------- Startup steps ----------

def boot():
    clear()
    time.sleep(3)
    progress_bar("Downloading SELF core & brain...", 5)
    progress_bar("Loading command engine...", 3)
    progress_bar("Finalizing & arming system...", 7)
    print()


def greeting():
    typewrite("Hello dear, I am ", GREEN, 0.06)
    typewrite("shadnex", GOLD, 0.12)
    typewrite(".\nTell me, are you a student?\n", GREEN, 0.06)
    typewrite("If you are, type Y and press Enter.\n", GREEN, 0.06)
    return ask_yes_no()


def agreement():
    clear()
    time.sleep(2)
    paragraphs = [
        "╔═ COMMITMENT AGREEMENT ═╗",
        "Dear student, before this system unlocks, you must give your word.",
        "1. You will use this tool properly and responsibly.",
        "2. You will never use it to harm, disturb or deceive anyone in a harmful way.",
        "3. You will not tamper with the script or its source code.",
        "4. You will not steal, copy or republish the code as your own.",
        "5. Your account, your actions and every result are YOUR responsibility.",
        "6. The developer accepts no responsibility for your use of this tool,",
        "   including warnings, penalties or account restrictions.",
        "Power without responsibility is just noise.",
        "Think carefully. Choose wisely.",
    ]
    width = 38  # fits a phone screen
    for paragraph in paragraphs:
        for line in textwrap.wrap(paragraph, width):
            typewrite(line + "\n", RED, 0.035)
        print()
        time.sleep(0.3)
    typewrite("Do you accept? ", RED, 0.05)
    return ask_yes_no()


def load_json(path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return {}


def save_json(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=4), encoding="utf-8")


def get_profile_name():
    name = load_json(PROFILE_FILE).get("full_name", "")
    if name:
        return name

    print(RED + "REQUIRED FIELD" + RESET)
    print("Enter your real first and last name.")
    print("(Persian may look reversed in Termux. That is fine;")
    print(" you can type it elsewhere and paste it here.)")
    while True:
        name = input(YELLOW + "Full name: " + RESET).strip()
        if len(name.split()) < 2:
            print(RED + "Please enter first AND last name." + RESET)
            continue
        print(f"You entered: {name}")
        if ask_yes_no("Is this information correct? [Y/N]: "):
            save_json(PROFILE_FILE, {"full_name": name})
            return name


# ---------- Dashboard & menu ----------

def dashboard(name, group_count):
    show_logo()
    print(GREEN + "The tool is fully ON." + RESET)
    print(f"Your name: {name}")
    progress_bar("Loading...", 2)
    print(f"Detected groups: {group_count}")
    print("Self mode: " + GREEN + "ACTIVE" + RESET)
    print("Commands:")
    for letter, (key, title) in FEATURES.items():
        state = GREEN + "ON" if settings[key] else RED + "OFF"
        print(f"  {letter} - {title}: {state}{RESET}")
    print()
    print(f"{WHITE}[ To turn a feature off or on, send its letter,")
    print(f"then answer {YELLOW}off{WHITE} to disable or {YELLOW}on{WHITE} to enable.")
    print(f"Press CTRL + C to stop. ]{RESET}")


async def ainput(prompt):
    """input() in a daemon thread, so the bot keeps running."""
    loop = asyncio.get_running_loop()
    future = loop.create_future()

    def reader():
        try:
            result, error = input(prompt), None
        except BaseException as exc:
            result, error = None, exc

        def done():
            if future.done():
                return
            if error:
                future.set_exception(error)
            else:
                future.set_result(result)

        loop.call_soon_threadsafe(done)

    threading.Thread(target=reader, daemon=True).start()
    return await future


async def menu(name, group_count):
    while True:
        dashboard(name, group_count)
        letter = (await ainput(YELLOW + "Letter (A/B/C): " + RESET)).strip().upper()
        if letter not in FEATURES:
            continue
        key, title = FEATURES[letter]
        answer = (await ainput(f"{title} -> on or off? ")).strip().lower()
        if answer in ("on", "off"):
            settings[key] = answer == "on"
            save_json(SETTINGS_FILE, settings)


# ---------- Bot ----------

def to_dict(value):
    if hasattr(value, "to_dict"):
        return value.to_dict()
    return value if isinstance(value, dict) else {}


def register_handler(bot, name):
    lock = asyncio.Lock()

    @bot.on_new_message()
    async def message_handler(event):
        raw = event.original_data
        if not isinstance(raw, dict) or raw.get("action") != "New":
            return
        chat = raw.get("object_guid", "")
        message = raw.get("message")
        if not chat.startswith("g0") or not isinstance(message, dict):
            return
        message_id = str(message.get("message_id") or raw.get("message_id") or "")
        kind = message.get("type")

        try:
            if kind in ("Poll", "Poll2"):
                if not settings["poll"]:
                    return
                poll = message.get("poll") or {}
                poll_id = poll.get("poll_id")
                if not poll_id or not poll.get("options"):
                    return
                async with lock:
                    if poll_id in processed_polls:
                        return
                    processed_polls.add(poll_id)
                    status = to_dict(await bot.get_poll_status(poll_id))
                    if status.get("poll_status", {}).get("selection_index") != -1:
                        return
                    await bot.vote_poll(poll_id=poll_id, selection_index=AUTO_VOTE_INDEX)
                    print(GREEN + "\n[+] Voted in a poll." + RESET)
                return

            if kind != "Text" or getattr(event, "is_me", False):
                return
            if message.get("author_object_guid") == getattr(bot, "guid", None):
                return
            text = message.get("text") or ""

            async with lock:
                if message_id and message_id in processed_messages:
                    return
                for keyword, config in AUTO_REPLIES.items():
                    if keyword not in text or not settings[config["feature"]]:
                        continue
                    cooldown_key = (chat, keyword)
                    last = reply_cooldowns.get(cooldown_key)
                    if last is not None and time.monotonic() - last < config["cooldown"]:
                        continue
                    await bot.send_message(
                        chat=chat,
                        text=config["response"].replace("[ F ]", name),
                        reply_to_message_id=message_id or None,
                    )
                    reply_cooldowns[cooldown_key] = time.monotonic()
                    if message_id:
                        processed_messages.add(message_id)
                    print(GREEN + "\n[+] Auto reply sent." + RESET)
                    break
        except Exception as error:
            print(RED + f"\n[ERROR] {type(error).__name__}: {error}" + RESET)


async def main():
    # A saved name means setup was already completed once
    name = load_json(PROFILE_FILE).get("full_name", "")
    first_run = not name

    if first_run:
        boot()
        if not greeting():
            print(RED + "This tool is for students only. Goodbye." + RESET)
            return
        if not agreement():
            print(RED + "Agreement rejected. Goodbye." + RESET)
            return
        show_logo()
        name = get_profile_name()
    else:
        show_logo()

    settings.update(load_json(SETTINGS_FILE))

    bot = Shad(session=SESSION_NAME, platform="shad_web",
               api_version=6, show_welcome=False)
    register_handler(bot, name)

    try:
        print(YELLOW + "[*] Connecting to Shad..." + RESET)
        await bot.start()  # asks for phone number and code on first login
        if first_run:
            print(GREEN + "Self activated. Please open your Shad account and")
            print("confirm that it was you who logged in." + RESET)
            countdown(10)

        chats = to_dict(await bot.get_chats(all_pages=True)).get("chats", [])
        group_count = sum(
            1 for c in chats
            if str(c.get("object_guid", "") if isinstance(c, dict)
                   else getattr(c, "object_guid", "")).startswith("g0")
        )

        tasks = [asyncio.create_task(bot.run()),
                 asyncio.create_task(menu(name, group_count))]
        done, _ = await asyncio.wait(tasks, return_when=asyncio.FIRST_COMPLETED)
        for task in done:
            task.result()
    except Exception as error:
        print(RED + f"[ERROR] {type(error).__name__}: {error}" + RESET)
    finally:
        try:
            await bot.close()
        except Exception:
            pass


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except (KeyboardInterrupt, EOFError):
        print(YELLOW + "\nSHADNEX stopped." + RESET)
