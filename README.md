# %100 – Android pil şarj göstergesi (v1.2)

- İlk açılışta üstte gösterme izni Android ayarlarından bir kez istenir. Sesli bildirim servisi otomatik başlar; izlemeyi etkinleştirme/durdurma düğmesi yoktur. İzin reddedildiyse uygulama içindeki izin metniyle tekrar istenebilir. Kablo olayları izin ekranını açmaz.
- Şarj bağlantısında bir kez **Bismillah**, pil ilk kez %100 olduğunda bir kez **Elhamdülillah. Şarj yüzde yüz.** der. Kablo çıkarılıp tekrar takılınca yeni oturum başlar.
- Bağlantı anında telefon kilitliyse, ekran Android tarafından aydınlatıldığında siyah şarj göstergesi kilidi kaldırmadan görünür. Telefon kilidi zaten çözülmüşse yalnızca ses duyulur; açık uygulamanın üzerine gösterge gelmez.
- Şarj göstergesinde merkezde parlak yüzde çemberi ve tam 100 siyah içli kutu vardır. Gerçek pil seviyesine göre alttan yukarı doğru yalnızca ince yeşil çerçeveleri oluşur.
- Şarj söküldüğünde, ekran kapandığında, kilit açıldığında veya göstergeye dokunulduğunda gösterge kapanır. Dokunma veya kilidi çözme aynı kablo oturumunda göstergeyi yeniden açmaz. Mevcut duvar kâğıdı ve kilit değiştirilmez; uygulama zorla ekran uyandırmaz veya uyanık tutmaz.
- Sunucu, reklam, analiz, konum, hesap veya internet izni yoktur. Türkçe kadın sesleri derleme sırasında Piper sinir ağı ve MIT lisanslı [İlkiz ses modeli](https://huggingface.co/ilkeraktuna/piper-tts-tr-ilkiz-medium) ile üretilir, güçlendirilir ve WAV olarak APK'ya gömülür. Telefonun medya ses ayarı değiştirilmez.
- Android'in pil, ekran ve kilit olaylarını dinler; sürekli sorgulama, sonsuz animasyon veya uyanık tutma kilidi yoktur. Pil yüzdesi değişmiyorsa ekran yeniden çizilmez.
- Android 8.0 ve üstü; compile/target API 35. Android 14+ özel amaçlı foreground service kullanır. Android, arka plan izleme servisini sistem arayüzünde gösterebilir. Telefonu sistem ayarlarından zorla durdurmak veya üretici pil kısıtlaması izlemeyi kesebilir; yeniden açmak gerekebilir.
- Üretici veya Android sürümü arka plandan kilit ekranı etkinliği açılmasını kısıtlayabilir. Bu durumda ses bildirimi çalışır, kilit ekranı değiştirilmez. Android fiziksel ekranı kendisi uyandırmazsa gösterge ekranın doğal açılışına kadar çizilmez.

## Derleme

GitHub Actions, Java 17, Android SDK 35 araçları (AAPT2, D8, zipalign, apksigner) ve Python/Piper kullanır. Gradle/Maven bağımlılığı olmadan doğrudan APK oluşturur. Android Studio için ayrıca Gradle projesi sağlanır. Derlemeden önce geometri ve bağlantı/ekran durumu testleri çalışır; APK imzası ve internet izninin olmadığı doğrulanır. Başarılı derlemelerde APK Releases ve Actions artifact olarak yayınlanır.

Yerel Linux derlemesi:

```sh
sudo apt-get install ffmpeg
python3 -m pip install piper-tts==1.3.0
bash tools/generate-audio.sh
bash tools/build-apk.sh     # ANDROID_HOME kurulmuş olmalıdır.
```

APK konumu: `100.apk`. Android Studio/Gradle ile alternatif derleme: `gradle :app:assembleDebug`. Test imzaları farklı derlemelerde değişebilir; önceki APK üzerine yüklenemezse kaldırıp yeniden yüklemek gerekir.
