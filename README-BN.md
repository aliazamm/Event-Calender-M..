# Event Calender M — PDF Share সংশোধিত সংস্করণ

## এই সংস্করণে
- আপনার দেওয়া index.html-এ PDF share function সংশোধন করা হয়েছে।
- Android WebView-তে PDF তৈরি হলে JavaScript bridge দিয়ে native Android Share Sheet খোলে।
- Android Share Sheet-এ WhatsApp, Gmail, Bluetooth/অন্যান্য অ্যাপ বেছে নেওয়া যায়।
- সাধারণ browser-এ Web Share API থাকলে সেটি ব্যবহার হবে; না থাকলে PDF ডাউনলোড হবে।
- PDF শেয়ার করার জন্য FileProvider ও androidx.core যুক্ত করা হয়েছে।

## গুরুত্বপূর্ণ Apps Script স্থাপন
এই ZIP-এর `index.html` হলো আপনার দেওয়া ফাইলের সংশোধিত কপি। এটি Apps Script Editor-এ থাকা পুরোনো `index.html`-এর জায়গায় সম্পূর্ণ বসিয়ে Save করুন এবং নতুন version Deploy করুন (Manage deployments > Edit > New version > Deploy)। Android APK-এর WebView-ও আলাদা করে নতুন করে GitHub Actions থেকে Build করতে হবে।

## GitHub
ZIP Extract করে এর ভেতরের ফাইলগুলো repository root-এ আপলোড করুন। `.github/workflows/android-apk.yml`-এর পথ ঠিক রাখুন। এরপর Actions থেকে Build workflow চালান।

## App configuration
- App name: Event Calender M
- Package: com.eventcalenderm.webviewapp
- Web App URL: নির্দিষ্ট Apps Script /exec URL
- Min SDK: 23; Target SDK: 35; Java 17; Gradle 8.9

## নোট
এটি source-level সংশোধন। আপনার Apps Script deployment ও Android ফোনে বাস্তব Build/Share পরীক্ষা না করে 100% পরীক্ষিত বলা যাবে না।
