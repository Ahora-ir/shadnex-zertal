# ⚡️ Shadnex Project
# انقلابی در آموزش های مجازی ! ( شاد ) ❗️
> [!NOTE]
> پروژه `Shadnex` محصول شرکت `Zertal` است. این ابزار به‌طور اختصاصی برای دانش‌آموزان در دوران آموزش آنلاین طراحی شده است تا در صورت عدم حضور فیزیکی یا توانایی حضور در کلاس، امکان اعلام حضور خودکار (از طریق تایپ یا شرکت در نظرسنجی‌ها)
> را داشته باشند.
بصورت کلی و خیلی خلاصه می‌توان گفت یعنی دیگر نیاز نیست کلاس های مجازی `شاد` را تحمل کرد و اعلام حضور را بصورت دستی هر بار اعلام کرد این سیستم امکان این را میدهد که این کار را بصورت خودکار و کاملا اتوماتیک اعلام حضور هم بصورت تایپی `( ارسال متن اعلام حضور )` و هم در شرکت نظرسنجی‌ های خاضری نیز بصورت خودکار اعلام حضور میکند. 

<p align="center">  
  <img src="assets/InShot_20261217_004411833.jpg" width="700">  
</p>

![Stars](https://img.shields.io/github/stars/USERNAME/REPOSITORY?style=flat&logo=github)
[![Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white)](https://discord.gg/INVITE)
[![Telegram](https://img.shields.io/badge/Telegram-Join-blue?logo=telegram)](https://t.me/Zertal_ir)
[![Rubika](https://img.shields.io/badge/Rubika-Join-blue?style=flat&logo=telegram&logoColor=white)](https://rubika.ir/Zertal_ir)


<p align="center">
  <img src="https://img.shields.io/badge/Version-V1.0.1-blue?style=for-the-badge">
  <img src="https://img.shields.io/badge/Created-2026-black?style=for-the-badge">
  <img src="https://img.shields.io/badge/Python-3-yellow?style=for-the-badge&logo=python&logoColor=white">
</p>

---

### 💡 درباره ابزار
با استفاده از این ابزار، نیازی به حضور آنی در اپلیکیشن شاد نیست؛ تنها کافی است اپلیکیشن **Termux** را نصب داشته باشید و اتصال اینترنت پایداری برقرار کنید.

> [!TIP]
> **نکته:** اگر برنامه ترموکس-Termux را ندارید، می‌توانید از لینک زیر دانلود کنید:
> [دانلود Termux از F-Droid](https://f-droid.org/repo/com.termux_1022.apk)

---

> [!TIP]
> **Termux چیست؟**
اگر با این برنامه آشنایی ندارید، Termux یک محیط شبیه‌ساز ترمینال قدرتمند برای اندروید است که اجازه می‌دهد دستورات و کدهای برنامه‌نویسی را مستقیماً در گوشی خود اجرا کنید. ابزار **Shadnex** باید در این محیط اجرا شود.

---



> [!WARNING] 
> ⚠️ نکات بسیار مهم (حتماً مطالعه کنید)
>   **اتصال اینترنت:** هنگام اجرای اسکریپت، اینترنت شما باید همواره روشن باشد تا فرآیند بدون تداخل انجام شود.
> **عدم استفاده از VPN:** در هنگام اجرای اسکریپت از فیلترشکن (VPN) استفاده **نکنید**؛ زیرا ممکن است در برقراری ارتباط با سرورهای شاد اختلال ایجاد شود.
> *   **اطلاعات شخصی:** سیستم در هنگام اجرا نام و نام خانوادگی شما را می‌پرسد. لطفاً نام خود را به صورت **دقیق و فارسی** وارد کنید. اطمینان داشته باشید که تمام اطلاعات شما کاملاً محرمانه باقی می‌ماند.
> *   **دسترسی به حافظه:** وقتی دستور `termux-setup-storage` را اجرا می‌کنید، حتماً اجازه دسترسی به حافظه (Storage Permission) را در گوشی خود تایید کنید.
> *   **جلوگیری از بسته شدن برنامه:** دستور `termux-wake-lock` به تنهایی تضمین نمی‌کند که سیستم اندروید برنامه را نبندد. برای اطمینان کامل، حتماً به **تنظیمات گوشی > باتری** رفته و گزینه **بهینه‌سازی مصرف باتری (Battery Optimization)** را برای برنامه Termux **غیرفعال (Off)** کنید.

---

### 🛠 دستورالعمل نصب و فعال‌سازی

#### ۱. نصب پیش‌نیازها
ابتدا دستورات زیر را در Termux وارد کنید:
```
pkg update && pkg upgrade
```
```
pkg install python
```
```
pkg install python3
```
```
pkg install git
```

---

#### ۲.📚 کتاب خانه ها :
```
pip install --upgrade pip
```
```
pip install MAXRubika==1.22.1 rich
```

---

#### ۳.📥 نصب اسکریپت " ابزار "
```
git clone https://github.com/Ahora-ir/shadnex-zertal.git
```

---

### ۴.📂 مجوز حافظه :
```
termux-setup-storage
```
---

#### ۵.💤 جلو گیری از خوابیدن برنامه :
```
termux-wake-lock
```

---

#### ۶.✅️ ورود به اسکریپت و اجرای آن :
```
cd ~/shadnex-zertal
```
```
python shadnex.py
```

---

> [!IMPORTANT] 
> **نکته:** اگر چنانچه مشکلی وجود داشت و در جایی از اسکریپت و اجرای آن به مشکل خوردین میتوانید به سازنده اطلاع دهید ! ایدی سازنده در تلگرام  : @AhuraSharifi


## 📊 PROJECT LANGUAGES

[![Top Languages](https://github-readme-stats.vercel.app/api/top-langs/?username=Ahora-ir&repo=shadnex-zertal&layout=compact&theme=dark)](https://github.com/Ahora-ir/shadnex-zertal)
