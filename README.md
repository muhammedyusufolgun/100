# %100 – Android pil şarj göstergesi

- Şarj bağlantısında bir kez **Bismillah**, pil ilk kez %100 olduğunda bir kez **Elhamdülillah. Şarj yüzde yüz.** der. Yeni bağlantı yeni oturumdur.
- Kilit açık ve ekran aktif olduğunda siyah zemin, merkezde parlak yüzde çemberi ve tam 100 siyah içli kutu. Gerçek pil seviyesine göre alttan yukarı doğru yalnızca ince yeşil çerçeveleri çizilir; içleri hiçbir zaman yeşille doldurulmaz. Her satır aynı yüksekliktedir; çemberi kesmez.
- Şarj sökülünce, ekran kapatılınca veya kilitlenince geçici pencere kapanır. Duvar kâğıdı asla değiştirilmez. Göstergeye dokunmak onu bir sonraki kablo bağlantısına kadar gizler.
- Sunucu, reklam, analiz, konum, hesabı veya internet izni yoktur. Türkçe sesler derleme sırasında Piper sinir ağı ve MIT lisanslı [İlkiz Türkçe kadın ses modeli](https://huggingface.co/ilkeraktuna/piper-tts-tr-ilkiz-medium) ile üretilir, ses seviyesi kompresör ve limiter ile güçlendirilir, WAV olarak APK'ya gömülür. Telefonda model, motor, ağ isteği veya ses sentezi yoktur. Telefonun medya ses ayarına müdahale edilmez.
- Geri planda Android'in pil ve ekran olaylarını dinler. Sürekli sorgulama, sonsuz animasyon veya uyanık tutma kilidi yoktur.
- Android 8.0 ve üstü; compile/target API 35. Android 14+ özel amaçlı foreground service kullanır. Android'in servis bildirimi sistem gereği gösterilebilir.
- İlk açılışta **İzlemeyi etkinleştir** düğmesine basın, diğer uygulamaların üzerinde gösterme iznini verin ve uygulamaya dönün. Bildirim izni, durdurma kontrolünü görünür kılar. Android veya üretici uygulamayı zorla durdurursa izleme için yeniden açmak gerekebilir. Medya ses düzeyi duyulabilir olmalıdır.
- Kilit ekranına çizim yapılmaz. Sistem çubukları ve kilit koruması Android'in denetiminde kalır.

## Derleme

GitHub Actions, Java 17, Android SDK 35 araçları (AAPT2, D8, zipalign, apksigner) ve Python/Piper kullanır. Gradle/Maven bağımlılığı olmadan doğrudan APK oluşturur. Android Studio için ayrıca Gradle projesi sağlanır. Derlemeden önce geometri testleri çalışır ve APK'nın imzası ile INTERNET izninin bulunmadığı doğrulanır. Başarılı derlemelerde APK Releases altında ve Actions artifact olarak yayınlanır.

Yerel Linux derlemesi:

```sh
sudo apt-get install ffmpeg
python3 -m pip install piper-tts==1.3.0
bash tools/generate-audio.sh
bash tools/build-apk.sh     # ANDROID_HOME kurulmuş olmalıdır.
```

APK konumu ve CI çıktısı: `100.apk`. Android Studio/Gradle ile alternatif derleme: `gradle :app:assembleDebug`. İlk sürüm test amaçlı debug imzasıyla oluşturulur; farklı bilgisayarda üretilen debug imzası farklı olabileceğinden sonraki imza geçişinde yeniden kurulum gerekebilir.
