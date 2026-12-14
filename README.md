<div dir="rtl" align="right">

<p align="center">
  <img src="./docs/screenshots/00_tarazino_hero_banner.svg" alt="بنر معرفی سامانه هوشمند مدیریت اقساط، بدهی، بازتأمین مالی و اسکنر ML Kit OCR ترازینو" width="100%" />
</p>

<h1 align="center">ترازینو (<bdi dir="ltr">Tarazino</bdi>)</h1>

<p align="center">
  <strong>سامانه بومی، راست‌به‌چپ و آفلاین‌پایه برای مدیریت هوشمند اقساط، وام‌های بانکی، اسکنر قرارداد <bdi dir="ltr">ML Kit OCR</bdi>، استراتژی‌های تسویه، بازتأمین مالی و آزادی از بدهی در اندروید</strong>
</p>

<p align="center">
  <a href="../../releases/latest/download/Tarazino-v0.3.apk"><img src="https://img.shields.io/badge/Download-Tarazino%20v0.3%20APK-14B8A6?style=for-the-badge&logo=android&logoColor=white" alt="دانلود مستقیم Tarazino v0.3 APK" /></a>
  <a href="../../releases/latest"><img src="https://img.shields.io/badge/Releases-v0.3%20Latest-DAB978?style=for-the-badge&logo=github&logoColor=111827" alt="GitHub Releases v0.3" /></a>
  <a href="#features"><img src="https://img.shields.io/badge/OCR-ML%20Kit%20On--Device-38BDF8?style=for-the-badge&logo=google&logoColor=042F2E" alt="Google ML Kit OCR" /></a>
  <a href="#architecture"><img src="https://img.shields.io/badge/Room%20SQLite-v10%20Local-0F766E?style=for-the-badge&logo=sqlite&logoColor=white" alt="Room SQLite v10" /></a>
  <a href="#security-privacy"><img src="https://img.shields.io/badge/Privacy-Offline--First%20Default-22C55E?style=for-the-badge&logo=shield&logoColor=white" alt="Offline-First Privacy" /></a>
</p>

---

## 📖 فهرست مطالب

- [معرفی پروژه](#overview)
- [قابلیت‌های کلیدی و جدید](#features)
- [نمای محیط‌های برنامه](#screenshots)
- [پشته فناوری و معماری](#architecture)
- [ساختار دایرکتوری پروژه](#structure)
- [پیش‌نیازها، ساخت و اجرای تست‌ها](#build-test)
- [امنیت، حریم خصوصی و انطباق Google Play](#security-privacy)
- [نسخه‌ها و دریافت فایل نصبی](#releases)

---

<a id="overview"></a>

## 🔍 معرفی پروژه

**ترازینو (<bdi dir="ltr">Tarazino</bdi>)** یک اپلیکیشن بومی اندروید است که برای حل مشکل پراکندگی اقساط، وام‌های بانکی، خریدهای اعتباری (<bdi dir="ltr">BNPL</bdi> مانند اسنپ‌پی و دیجی‌پی)، صندوق‌های خانگی و چک‌های صیادی در زیست‌بوم مالی ایران طراحی شده است.

ترازینو فراتر از یک دفترچه یادآور ساده عمل می‌کند و با ترکیب موتورهای تحلیلی آفلاین، بینایی ماشین روی دستگاه (<bdi dir="ltr">ML Kit OCR</bdi>) و ابزارهای بصری برنامه‌ریزی مالی، بر چهار اصل مهندسی بنا شده است:

1. **آفلاین‌پیشه و حریم خصوصی کامل:** پایگاه داده اصلی برنامه (<bdi dir="ltr">Room SQLite v10</bdi> با مهاجرت‌های خودکار) به‌صورت محلی روی گوشی نگهداری می‌شود و تمامی قابلیت‌های نیازمند اینترنت به‌صورت پیش‌فرض غیرفعال هستند.
2. **تقویم شمسی دقیق و دقت محاسباتی عدد صحیح:** استفاده از تقویم جلالی با چرخه کبیسه ۳۳ ساله، نمایش حروفی مبالغ فارسی، جداسازی ارقام با کاراکترهای استاندارد <bdi dir="ltr">BiDi</bdi> و محاسبه تمام مبالغ بر پایه اعداد صحیح ۶۴ بیتی (<bdi dir="ltr">Long</bdi>) بدون خطای اعشار.
3. **هوش تحلیلی و تصمیم‌یار بدهی:** مقایسه تصویری «بهمن در برابر گلوله برفی»، پیشنهادگر هوشمند اولویت تسویه برای کمینه‌سازی سود، محاسبه‌گر بازتأمین مالی (<bdi dir="ltr">Refinancing</bdi>)، خط زمانی نقاط عطف تسویه ماهانه و سیستم نشان‌های دستاورد.
4. **سازماندهی حرفه‌ای و اسناد رسمی:** اسکنر قرارداد وام از عکس رسید با <bdi dir="ltr">ML Kit</bdi>، فیلتر دسته‌بندی تعهدات، برچسب‌های رنگی (شخصی / کاری / مشترک)، پیوست عکس رسید روی اقساط پرداخت‌شده و تولید مستقیم <bdi dir="ltr">PDF</bdi> رنگی <bdi dir="ltr">A4</bdi> و اکسل راست‌به‌چپ.

---

<a id="features"></a>

## ✨ قابلیت‌های کلیدی و جدید

### 📷 ۱. اسکنر هوشمند قرارداد وام و رسید (<bdi dir="ltr">CameraX + Google ML Kit OCR</bdi>)
- **استخراج خودکار پارامترهای کلیدی از عکس رسید:** شناسایی خودکار **مبلغ اصل وام (<bdi dir="ltr">Principal</bdi>)**، **نرخ سود سالانه (<bdi dir="ltr">APR %</bdi>)** و **تعداد اقساط (<bdi dir="ltr">Installment Count</bdi>)** به‌همراه مبلغ قسط، تاریخ سررسید شمسی/میلادی و کد پیگیری به‌صورت ۱۰۰٪ آفلاین روی دستگاه.
- **بازسازی هوشمند سطرهای دوستونی و تقویت کنتراست:** تصحیح خودکار چرخش <bdi dir="ltr">EXIF</bdi> عکس‌های گالری، پردازش دوباره با تقویت کنتراست برای رسیدهای کاغذی کم‌رنگ، جفت‌سازی مکانی ستون‌های فارسی (<bdi dir="ltr">RTL</bdi>) و انگلیسی (<bdi dir="ltr">LTR</bdi>) با استفاده از مختصات <bdi dir="ltr">ML Kit Bounding Box</bdi>، تبدیل خودکار ریال به تومان و تبدیل مدت سال به تعداد ماه (مانند «۳ سال» ← ۳۶ قسط).
- **پیش‌نمایش بصری و نوار ۳ شاخصه تأیید:** نمایش تصویر رسید اسکن‌شده همراه با کلید روشن/خاموش کادرهای تشخیص متن <bdi dir="ltr">ML Kit</bdi>، نمایش منبع هر فیلد («استخراج با <bdi dir="ltr">ML Kit</bdi>» / «محاسبه‌ای» / «ورود دستی»)، برآورد خودکار نرخ سود در صورت نبود درصد روی رسید و ثبت مستقیم در فرم وام جدید یا تطبیق با قسط پرداخت‌نشده.
- **دسترسی تک‌لمسی از همه‌جا:** قابل اجرا از داشبورد اصلی، نوار ابزار پوشه اقساط (<bdi dir="ltr">Portfolio</bdi>) و ویزارد ثبت تعهد جدید، با استفاده از <bdi dir="ltr">Android Photo Picker</bdi> بدون نیاز به مجوز دسترسی کل گالری.

### 🤖 ۲. موتور هوش مصنوعی، نمودار استراتژی و بازتأمین مالی
- **پیشنهادگر هوشمند اولویت تسویه بدهی (<bdi dir="ltr">AI Smart Debt Payoff Engine</bdi>):** تحلیل همه‌جانبه وام‌های فعال و پیشنهاد دقیق‌ترین ترتیب تسویه برای کمینه‌سازی کل هزینه سود و بهره (با پشتیبانی از <bdi dir="ltr">Firebase AI Logic</bdi> در صورت فعال‌سازی دستی و موتور قطعی آفلاین).
- **مقایسه تصویری «گلوله برفی» در برابر «بهمن» (<bdi dir="ltr">Snowball vs. Avalanche Studio</bdi>):** نمودار تعاملی مقایسه روند کاهش مانده کل بدهی و سود انباشته در طول زمان، نمایش اختلاف کل سود پرداختی و تعداد ماه‌های صرفه‌جویی‌شده تا آزادی کامل از بدهی.
- **محاسبه‌گر مقایسه بازتأمین مالی و تجمیع وام (<bdi dir="ltr">Loan Refinancing Comparison Calculator</bdi>):** انتخاب چند بدهی پربهره و مقایسه تجمیع آن‌ها در یک وام جدید با نرخ سود پایین‌تر؛ محاسبه دقیق اختلاف قسط ماهانه، نقطه سربه‌سر (<bdi dir="ltr">Break-Even Month</bdi>)، اثر کارمزد تشکیل پرونده و کل صرفه‌جویی خالص در سود.
- **خط زمانی تعاملی نقاط عطف تسویه بدهی‌ها (<bdi dir="ltr">Interactive Payoff Milestones Timeline</bdi>):** نمایش ماه‌به‌ماه تقویم شمسی برای تمام بدهی‌های فعال با برجسته‌سازی دقیق ماه‌هایی که هر وام به‌طور کامل تسویه می‌شود و میزان جریان نقدینگی آزادشده در هر مرحله.

### 🗂️ ۳. سازماندهی پیشرفته تعهدات، برچسب رنگی و تاریخچه رسیدها
- **نوار فیلتر دسته‌بندی تعهدات فعال (<bdi dir="ltr">Category Filter Pill Row</bdi>):** فیلتر و مرتب‌سازی آنی لیست وام‌های فعال بر اساس نوع تعهد شامل **مسکن (<bdi dir="ltr">Mortgage</bdi>)**، **شخصی (<bdi dir="ltr">Personal</bdi>)**، **کارت اعتباری / <bdi dir="ltr">BNPL</bdi>**، خودرو و دسته‌بندی‌های سفارشی کاربر.
- **برچسب‌های رنگی و عناوین اختصاصی وام‌ها (<bdi dir="ltr">Custom Color Tags & Labels</bdi>):** تفکیک فوری تعهدات **شخصی**، **کاری** و **مشترک** با پالت رنگ اختصاصی، برچسب دلخواه روی کارت هر وام، نمودار سهم هر گروه در کل بدهی و فیلتر تک‌لمسی در سبد تعهدات (ذخیره‌سازی پایدار در <bdi dir="ltr">Room v10</bdi>).
- **پیوست عکس رسید و یادداشت روی اقساط پرداخت‌شده (<bdi dir="ltr">Inline Receipt Attachment & Notes</bdi>):** ثبت تصویر رسید بانکی (از طریق <bdi dir="ltr">PickVisualMedia</bdi> بدون مجوز)، شماره پیگیری، تاریخ پرداخت واقعی و یادداشت اختصاصی به‌صورت مستقیم روی هر ردیف تاریخچه پرداخت‌ها.
- **ساختار درختی ۴گانه و تسویه گروهی:** سازماندهی طرف‌حساب‌ها در ۴ پوشه اصلی (خریدهای اقساطی، بانک‌ها، صندوق‌های خانگی و اشخاص/چک صیادی)، ذخیره شماره کارت و شبا و تسویه هم‌زمان چند قسط.

### 🏆 ۴. گیمیفیکیشن، داشبورد ماژولار، حریم خصوصی و گزارش رسمی
- **سیستم نشان‌های دستاورد تسویه بدهی (<bdi dir="ltr">Gamified Achievement Badges</bdi>):** آزادسازی خودکار نشان‌ها و سطوح انگیزشی هم‌زمان با عبور درصد تسویه کل بدهی‌ها از نقاط عطف (۱۰٪، ۲۵٪، ۵۰٪، ۷۵٪ و ۱۰۰٪ آزادی از بدهی) به‌همراه نشان‌های خوش‌حسابی بدون تأخیر.
- **داشبورد فرماندهی چیدمان‌پذیر (<bdi dir="ltr">Reorderable Grid</bdi>):** جابه‌جایی و پین کردن ماژول‌هایی مانند «رادار سلامت مالی ۵ بُعدی»، «ردیاب گلوله برفی»، «نشان‌های دستاورد»، «خط زمانی تسویه»، «بازتأمین مالی»، «زمان‌بند پرداخت بر اساس چرخه درآمد» و «نکته مالی روزانه».
- **مرکز متمرکز «اتصال و حریم خصوصی»:** حالت پیش‌فرض ۱۰۰٪ آفلاین، فعال‌سازی دستی و انتخابی سرویس‌های آنلاین، ورود کلید <bdi dir="ltr">API</bdi> یا آدرس سرور <bdi dir="ltr">HTTPS</bdi> رمزنگاری‌شده با <bdi dir="ltr">Keystore</bdi>، محدودیت اجرا روی وای‌فای و ناشناس‌سازی داده‌ها.
- **گزارش‌گیری و چاپ رسمی <bdi dir="ltr">A4</bdi>، پوسته‌ها و ویجت:** تولید بومی برگه <bdi dir="ltr">PDF</bdi> رنگی <bdi dir="ltr">A4</bdi> با فونت فارسی، خروجی اکسل راست‌به‌چپ (<bdi dir="ltr">.xls</bdi>) و <bdi dir="ltr">.csv</bdi> با <bdi dir="ltr">UTF-8 BOM</bdi>، ۷ پوسته شب و روز، ویجت صفحه اصلی، قفل پین <bdi dir="ltr">SHA-256</bdi>، بیومتریک و <bdi dir="ltr">FLAG_SECURE</bdi>.

---

<a id="screenshots"></a>

## 📱 نمای محیط‌های برنامه

### ۱. داشبورد ماژولار و پوشه درختی اقساط + اسکنر ارتقایافته <bdi dir="ltr">ML Kit OCR</bdi>

<table width="100%" dir="rtl">
  <thead>
    <tr>
      <th width="50%" align="center">داشبورد چیدمان‌پذیر، رادار سلامت و گلوله برفی</th>
      <th width="50%" align="center">فیلتر دسته‌ها، برچسب رنگی و اسکنر <bdi dir="ltr">ML Kit OCR</bdi></th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center">
        <img src="./docs/screenshots/01_dashboard_rtl.svg" alt="نمای داشبورد ماژولار ترازینو" width="320" />
      </td>
      <td align="center">
        <img src="./docs/screenshots/02_tree_portfolio_rtl.svg" alt="پوشه اقساط و اسکنر ML Kit OCR با پیش‌نمایش کادرهای تشخیص متن" width="320" />
      </td>
    </tr>
    <tr>
      <td align="right">
        کارت خلاصه ماه جاری با نمایش دقیق «میلیون» و «میلیارد»، ماژول‌های قابل اولویت‌بندی، رادار سلامت مالی ۵ بُعدی، ردیاب گلوله برفی و کنترل آفلاین نکته مالی.
      </td>
      <td align="right">
        فیلتر سریع مسکن/شخصی/کارت اعتباری، کارت‌های دارای برچسب رنگی و اسکنر <bdi dir="ltr">ML Kit OCR</bdi> با نوار ۳ شاخصه اصل وام، نرخ سود و تعداد اقساط به‌همراه پیش‌نمایش کادرهای تشخیص متن روی عکس رسید.
      </td>
    </tr>
  </tbody>
</table>

### ۲. قابلیت‌های جدید هوشمند: پیشنهادگر <bdi dir="ltr">AI</bdi>، نمودار بهمن/گلوله برفی، بازتأمین مالی، خط زمانی، برچسب رنگی و پیوست رسید

<table width="100%" dir="rtl">
  <thead>
    <tr>
      <th width="33%" align="center">پیشنهادگر AI، نمودار استراتژی و نشان‌ها</th>
      <th width="33%" align="center">محاسبه‌گر بازتأمین مالی و خط زمانی تسویه</th>
      <th width="33%" align="center">برچسب‌های رنگی و پیوست عکس رسید</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center">
        <img src="./docs/screenshots/06_ai_payoff_and_strategy_charts_rtl.svg" alt="پیشنهادگر هوشمند اولویت تسویه، نمودار بهمن در برابر گلوله برفی و نشان‌های دستاورد" width="260" />
      </td>
      <td align="center">
        <img src="./docs/screenshots/07_refinancing_and_payoff_timeline_rtl.svg" alt="محاسبه‌گر مقایسه بازتأمین مالی و خط زمانی تعاملی نقاط عطف تسویه بدهی‌ها" width="260" />
      </td>
      <td align="center">
        <img src="./docs/screenshots/08_color_tags_and_receipt_notes_rtl.svg" alt="برچسب‌های رنگی شخصی/کاری/مشترک و پنجره پیوست عکس رسید و یادداشت" width="260" />
      </td>
    </tr>
    <tr>
      <td align="right">
        پیشنهاد هوشمند اولویت تسویه برای حداقل‌سازی کل سود، نمودار مقایسه‌ای بهمن در برابر گلوله برفی و سیستم نشان‌های گیمیفای در نقاط عطف ۱۰٪ تا ۱۰۰٪ تسویه.
      </td>
      <td align="right">
        محاسبه‌گر تجمیع و بازتأمین مالی وام‌های پربهره با نقطه سربه‌سر و صرفه‌جویی خالص سود، همراه با خط زمانی ماهانه شمسی برای مشاهده ماه دقیق تسویه هر وام.
      </td>
      <td align="right">
        جداسازی رنگی بدهی‌های شخصی، کاری و مشترک با نمودار سهم هر دسته، به‌همراه پنجره پیوست تصویر رسید بانکی، کد پیگیری و یادداشت روی هر قسط پرداخت‌شده.
      </td>
    </tr>
  </tbody>
</table>

### ۳. زمان‌بند پرداخت، مرکز اتصال و حریم خصوصی، پوسته‌های شب/روز و چاپ رسمی <bdi dir="ltr">A4</bdi>

<table width="100%" dir="rtl">
  <thead>
    <tr>
      <th width="33%" align="center">زمان‌بند خودکار و پیش‌بینی نقدینگی</th>
      <th width="33%" align="center">تنظیمات اتصال و حریم خصوصی</th>
      <th width="33%" align="center">پوسته‌های شب/روز و گزارش <bdi dir="ltr">A4</bdi></th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center">
        <img src="./docs/screenshots/03_intelligence_rtl.svg" alt="مرکز هوش مالی و زمان‌بند خودکار ترازینو" width="260" />
      </td>
      <td align="center">
        <img src="./docs/screenshots/04_connectivity_privacy_rtl.svg" alt="مرکز کنترل اتصال و حریم خصوصی ترازینو" width="260" />
      </td>
      <td align="center">
        <img src="./docs/screenshots/05_themes_and_a4_report_rtl.svg" alt="سوئیچر پوسته و استودیو چاپ رسمی A4 ترازینو" width="260" />
      </td>
    </tr>
    <tr>
      <td align="right">
        پیشنهاد بهترین روز پرداخت ماه بر اساس چرخه درآمد، پیش‌بینی هوشمند کسری نقدینگی و شبیه‌ساز تسویه زودهنگام.
      </td>
      <td align="right">
        مدیریت حالت پیش‌فرض آفلاین، فعال‌سازی دستی سرویس‌های اینترنتی، ورود کلید و آدرس سرور <bdi dir="ltr">HTTPS</bdi>، محدودیت وای‌فای و محافظت صفحه.
      </td>
      <td align="right">
        سوئیچ میان ۷ پوسته شب و روز (از جمله فیروزه تیره و تاریک پُرکنتراست شبانه) و خروجی مستقیم <bdi dir="ltr">PDF</bdi> رنگی <bdi dir="ltr">A4</bdi> و اکسل راست‌به‌چپ.
      </td>
    </tr>
  </tbody>
</table>

---

<a id="architecture"></a>

## 🛠️ پشته فناوری و معماری

پروژه از الگوی معماری لایه‌بندی‌شده (<bdi dir="ltr">Clean Architecture / MVVM</bdi>) پیروی می‌کند و بیش از **۶۰ موتور دامنه خالص (<bdi dir="ltr">Pure Kotlin</bdi>)** در لایه‌های <bdi dir="ltr">domain</bdi> و <bdi dir="ltr">core</bdi> بدون وابستگی به فریم‌ورک اندروید پیاده‌سازی و با تست‌های واحد <bdi dir="ltr">JVM</bdi> پوشش داده شده‌اند.

<table width="100%" dir="rtl">
  <thead>
    <tr>
      <th align="right">لایه</th>
      <th align="right">فناوری‌ها و ابزارها</th>
      <th align="right">مسئولیت</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="right"><strong>رابط کاربری (<bdi dir="ltr">UI</bdi>)</strong></td>
      <td align="right"><bdi dir="ltr">Kotlin, Jetpack Compose, Material 3, Canvas Charts, Vazirmatn</bdi></td>
      <td align="right">صفحات راست‌به‌چپ واکنشی، نمودارهای تعاملی استراتژی و خط زمانی، ۷ پوسته، ویجت و پیش‌نمایش <bdi dir="ltr">A4</bdi></td>
    </tr>
    <tr>
      <td align="right"><strong>بینایی ماشین و اسکن <bdi dir="ltr">OCR</bdi></strong></td>
      <td align="right"><bdi dir="ltr">CameraX 1.5, Google ML Kit Text Recognition, ExifInterface, PickVisualMedia</bdi></td>
      <td align="right">اسکن آفلاین قرارداد و عکس رسید، تصحیح <bdi dir="ltr">EXIF</bdi>، تقویت کنتراست، بازسازی مکانی ستون‌ها و رسم کادر <bdi dir="ltr">OCR</bdi></td>
    </tr>
    <tr>
      <td align="right"><strong>منطق و هسته (<bdi dir="ltr">Core / Domain</bdi>)</strong></td>
      <td align="right"><bdi dir="ltr">Pure Kotlin, Coroutines, StateFlow</bdi></td>
      <td align="right">تقویم جلالی، تحلیلگر <bdi dir="ltr">OCR</bdi>، پیشنهادگر تسویه، بهمن/گلوله برفی، بازتأمین مالی، خط زمانی، نشان‌ها و برچسب‌های رنگی</td>
    </tr>
    <tr>
      <td align="right"><strong>ذخیره‌سازی و امنیت</strong></td>
      <td align="right"><bdi dir="ltr">Room SQLite (v10 + Migrations 1→10), Android Keystore AES-256-GCM, BiometricPrompt</bdi></td>
      <td align="right">ذخیره‌سازی محلی با مهاجرت ایمن اسکیما، پیوست رسیدها، برچسب‌های رنگی، قفل پین <bdi dir="ltr">SHA-256</bdi> و پشتیبان <bdi dir="ltr">JSON</bdi></td>
    </tr>
    <tr>
      <td align="right"><strong>سرویس‌های آنلاین اختیاری</strong></td>
      <td align="right"><bdi dir="ltr">Firebase AI Logic (App Check) / Custom HTTPS REST</bdi></td>
      <td align="right">پیشنهادگر هوشمند <bdi dir="ltr">AI</bdi>، نکته مالی روزانه و همگام‌سازی ابری شخصی (صرفاً در صورت فعال‌سازی دستی کاربر)</td>
    </tr>
    <tr>
      <td align="right"><strong>گزارش‌سازی و تست</strong></td>
      <td align="right"><bdi dir="ltr">Android PdfDocument, WorkManager, JUnit 4, Robolectric</bdi></td>
      <td align="right">تولید <bdi dir="ltr">PDF</bdi> رنگی <bdi dir="ltr">A4</bdi>، اکسل <bdi dir="ltr">XLS/CSV</bdi>، یادآور پس‌زمینه و بیش از ۳۴ مجموعه تست واحد در لایه دامنه</td>
    </tr>
  </tbody>
</table>

```mermaid
graph TD
    UI[رابط کاربری راست‌به‌چپ Jetpack Compose • نمودارهای تعاملی و ۷ پوسته]
    VM[TarazinoViewModel • مدیریت وضعیت واکنشی و دروازه‌های اتصال]
    SCAN[لایه Scanner • CameraX + ML Kit OCR + تصحیح EXIF و کادرهای متن]
    PRIV[ConnectivityPrivacyEngine • حالت پیش‌فرض آفلاین و آستانه‌های شبکه]
    DOMAIN[لایه Domain • تحلیلگر OCR، پیشنهادگر AI، بهمن/گلوله برفی، بازتأمین مالی، خط زمانی، نشان‌ها و برچسب رنگی]
    CORE[لایه Core • تقویم جلالی، فرمت BiDi مبالغ، خزانه کلید AES-256-GCM]
    EXP[لایه Export • رندر بومی PDF A4 و اکسل راست‌به‌چپ]
    DB[(پایگاه داده محلی Room SQLite v10 + پیوست رسیدها + پشتیبان JSON)]
    OPT[سرویس‌های آنلاین اختیاری • Firebase AI Logic / همگام‌سازی HTTPS]

    UI --> VM
    UI --> SCAN
    SCAN --> DOMAIN
    VM --> PRIV
    VM --> DOMAIN
    VM --> CORE
    VM --> EXP
    VM --> DB
    PRIV -. فقط پس از مجوز دستی کاربر .-> OPT
    VM -.-> OPT
```

---

<a id="structure"></a>

## 📂 ساختار دایرکتوری پروژه

<div dir="ltr" align="left">

```text
├── .github/workflows/
│   └── release-apk.yml                # پایپ‌لاین خودکار ساخت و انتشار ریلیز در GitHub Releases
├── docs/screenshots/                  # بنر و ۸ نمای برداری SVG از محیط‌های اصلی و جدید برنامه
├── releases/                          # خروجی بسته‌های نصبی و فایل‌های SHA-256 هر نسخه
├── app/
│   ├── build.gradle.kts               # پیکربندی ماژول اندروید، نسخه و وابستگی‌ها
│   └── src/
│       ├── main/java/com/example/
│       │   ├── MainActivity.kt        # نقطه ورود، کنترل FLAG_SECURE، مودال‌ها و ناوبری اصلی
│       │   ├── ai/                    # سرویس‌های آنلاین اختیاری (AI Smart Payoff، نکته روزانه، همگام‌سازی HTTPS)
│       │   ├── core/                  # تقویم جلالی، حروف‌نگار مبالغ، رمزنگاری Keystore و پین
│       │   ├── data/                  # موجودیت‌ها، DAO، دیتابیس Room v10 (مهاجرت‌های 1 تا 10) و مخزن داده
│       │   ├── domain/                # ۶۰+ موتور خالص: OCR، پیشنهادگر تسویه، بهمن/گلوله برفی، بازتأمین مالی، خط زمانی، نشان‌ها و برچسب رنگی
│       │   ├── export/                # موتور خروجی PDF A4، اکسل راست‌به‌چپ و CSV
│       │   ├── notification/          # یادآورهای پس‌زمینه اقساط با WorkManager
│       │   ├── scanner/               # موتور CameraContractOcrHelper (ML Kit OCR، EXIF، تقویت کنتراست و کادرها)
│       │   ├── ui/                    # ViewModel، صفحات، کامپوننت‌های ماژولار و سیستم ۷ پوسته
│       │   └── widget/                # ویجت ثبت سریع صفحه اصلی اندروید
│       └── test/java/com/example/     # بیش از ۳۴ مجموعه تست واحد JVM برای موتورهای مالی، OCR و تقویم
├── gradle/libs.versions.toml          # کاتالوگ متمرکز نسخه کتابخانه‌ها
├── RELEASE_NOTES_v0.3.md              # شرح کامل تغییرات نسخه ۰.۳ برای صفحه Releases
├── RELEASE_NOTES_v0.2.md              # شرح تغییرات نسخه ۰.۲
└── RELEASE_NOTES_v0.1.md              # شرح تغییرات نسخه ۰.۱
```

</div>

---

<a id="build-test"></a>

## ⚙️ پیش‌نیازها، ساخت و اجرای تست‌ها

### پیش‌نیازها

- <bdi dir="ltr">JDK 21 (Temurin) / JDK 17+</bdi>
- <bdi dir="ltr">Android SDK (compileSdk 36, minSdk 24)</bdi>
- <bdi dir="ltr">Gradle Wrapper (./gradlew)</bdi>

### ساخت بسته نصبی اندروید

<div dir="ltr" align="left">

```bash
# اطمینان از وجود keystore برای امضای بیلد دیباگ (در محیط‌های کلون‌شده)
base64 -d debug.keystore.base64 > debug.keystore

# ساخت فایل APK
./gradlew assembleDebug
```

</div>

فایل خروجی در مسیر زیر تولید می‌شود:
<bdi dir="ltr"><code>app/build/outputs/apk/debug/app-debug.apk</code></bdi>

### اجرای تست‌های واحد

<div dir="ltr" align="left">

```bash
./gradlew :app:testDebugUnitTest \
  --tests "com.example.core.*" \
  --tests "com.example.domain.*" \
  --tests "com.example.ui.theme.*" \
  --tests "com.example.export.*" \
  --tests "com.example.widget.*"
```

</div>

---

<a id="security-privacy"></a>

## 🔒 امنیت، حریم خصوصی و انطباق <bdi dir="ltr">Google Play</bdi>

- **حالت پیش‌فرض بدون اینترنت:** بلافاصله پس از نصب، تمامی اتصالات خروجی (شامل تحلیل هوشمند آنلاین و همگام‌سازی ابری) در وضعیت `Disabled` قرار دارند و هیچ داده‌ای از گوشی خارج نمی‌شود.
- **حداقل مجوزها و انتخابگر عکس بدون مجوز (<bdi dir="ltr">Play Policy Compliant</bdi>):** برای اسکن عکس رسید و پیوست تصویر رسید در تاریخچه پرداخت‌ها از <bdi dir="ltr">Android Photo Picker (PickVisualMedia)</bdi> بدون درخواست مجوزهای گسترده حافظه (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`) استفاده می‌شود و مجوز `CAMERA` تنها هنگام استفاده از دوربین زنده در زمان اجرا درخواست می‌گردد.
- **جداسازی و رمزنگاری کلیدهای کاربر:** کلیدهای <bdi dir="ltr">API</bdi> و توکن‌های همگام‌سازی ابری که کاربر به‌صورت اختیاری وارد می‌کند، با کلید سخت‌افزاری <bdi dir="ltr">Android Keystore (AES-256-GCM)</bdi> رمزنگاری شده و هرگز در فایل‌های خروجی پشتیبان <bdi dir="ltr">JSON</bdi> قرار نمی‌گیرند.
- **اعتبارسنجی امن نشانی‌ها:** برای سرورهای اختصاصی تنها پروتکل رمزنگاری‌شده <bdi dir="ltr">HTTPS</bdi> پذیرفته می‌شود و آدرس‌های محلی یا شبکه خصوصی مسدود می‌گردند.
- **کنترل‌های فیزیکی و محیطی:** پشتیبانی از قفل پین هش‌شده (<bdi dir="ltr">SHA-256</bdi>)، ورود بیومتریک، مسدودسازی اسکرین‌شات و نمای برنامه‌های اخیر (<bdi dir="ltr">FLAG_SECURE</bdi>) و مخفی‌سازی مبالغ در محیط برنامه و ویجت.

---

<a id="releases"></a>

## 📦 نسخه‌ها و دانلود مستقیم فایل نصبی (<bdi dir="ltr">Releases</bdi>)

برای نصب آخرین نسخه پایدار (**ترازینو ۰.۳**) روی اندروید ۷.۰ به بالا، می‌توانید فایل نصبی (<bdi dir="ltr">APK</bdi>) را به‌صورت مستقیم از جدول زیر یا از صفحه رسمی انتشارهای گیت‌هاب دریافت کنید:

<p align="center">
  <a href="../../releases/latest/download/Tarazino-v0.3.apk"><img src="https://img.shields.io/badge/%D8%AF%D8%A7%D9%86%D9%84%D9%88%D8%AF%20%D9%85%D8%B3%D8%AA%D9%82%DB%8C%D9%85-Tarazino--v0.3.apk-14B8A6?style=for-the-badge&logo=android&logoColor=white" alt="دانلود مستقیم Tarazino-v0.3.apk" /></a>
  <a href="../../releases/tag/v0.3"><img src="https://img.shields.io/badge/%D8%B5%D9%81%D8%AD%D9%87%20%D8%A7%D9%86%D8%AA%D8%B4%D8%A7%D8%B1-Release%20v0.3-DAB978?style=for-the-badge&logo=github&logoColor=111827" alt="صفحه انتشار نسخه v0.3" /></a>
</p>

<table width="100%" dir="rtl">
  <thead>
    <tr>
      <th align="right">نسخه</th>
      <th align="right">دانلود مستقیم <bdi dir="ltr">APK</bdi></th>
      <th align="right">کد کنترلی <bdi dir="ltr">SHA-256</bdi></th>
      <th align="right">شرح تغییرات و صفحه <bdi dir="ltr">Release</bdi></th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="right"><strong><bdi dir="ltr">v0.3</bdi> (آخرین نسخه ⭐)</strong></td>
      <td align="right"><a href="../../releases/download/v0.3/Tarazino-v0.3.apk"><strong><bdi dir="ltr">Tarazino-v0.3.apk</bdi></strong></a></td>
      <td align="right"><a href="../../releases/download/v0.3/Tarazino-v0.3.apk.sha256"><bdi dir="ltr">Tarazino-v0.3.apk.sha256</bdi></a></td>
      <td align="right"><a href="./RELEASE_NOTES_v0.3.md"><bdi dir="ltr">RELEASE_NOTES_v0.3.md</bdi></a> • <a href="../../releases/tag/v0.3">صفحه انتشار</a></td>
    </tr>
    <tr>
      <td align="right"><bdi dir="ltr">v0.2</bdi></td>
      <td align="right"><a href="../../releases/download/v0.2/Tarazino-v0.2.apk"><bdi dir="ltr">Tarazino-v0.2.apk</bdi></a></td>
      <td align="right"><a href="../../releases/download/v0.2/Tarazino-v0.2.apk.sha256"><bdi dir="ltr">Tarazino-v0.2.apk.sha256</bdi></a></td>
      <td align="right"><a href="./RELEASE_NOTES_v0.2.md"><bdi dir="ltr">RELEASE_NOTES_v0.2.md</bdi></a> • <a href="../../releases/tag/v0.2">صفحه انتشار</a></td>
    </tr>
    <tr>
      <td align="right"><bdi dir="ltr">v0.1</bdi></td>
      <td align="right"><a href="../../releases/download/v0.1/Tarazino-v0.1.apk"><bdi dir="ltr">Tarazino-v0.1.apk</bdi></a></td>
      <td align="right"><a href="../../releases/download/v0.1/Tarazino-v0.1.apk.sha256"><bdi dir="ltr">Tarazino-v0.1.apk.sha256</bdi></a></td>
      <td align="right"><a href="./RELEASE_NOTES_v0.1.md"><bdi dir="ltr">RELEASE_NOTES_v0.1.md</bdi></a> • <a href="../../releases/tag/v0.1">صفحه انتشار</a></td>
    </tr>
  </tbody>
</table>

- 👉 **[مشاهده آرشیو کامل تمامی نسخه‌ها در صفحه <bdi dir="ltr">GitHub Releases</bdi>](../../releases)**

</div>
