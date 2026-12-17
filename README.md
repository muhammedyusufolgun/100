# %100 – Android pil şarj göstergesi (v1.4)

- İlk açılışta üstte gösterme izni Android ayarlarından bir kez istenir. Sesli bildirim servisi otomatik başlar; açma/kapatma düğmesi yoktur. İzin verilmezse uygulama içindeki izin metniyle tekrar istenebilir. Kablo olayları izin ekranını açmaz.
- Her yeni şarj bağlantısında **Bismillah**, pil ilk kez %100 olduğunda **Elhamdülillah. Şarj yüzde yüz.** der. Kablo çıkarılıp tekrar takılınca yeni oturum başlar. Doğrudan bağlantı/çıkarma olayları ve gerçek pil seviyesi birlikte kullanılır; çift bildirim ve eski pil verileri oturumu çoğaltmaz.
- Telefon zaten kilitliyse, her yeni kablo bağlantısı kilidi çözmeden siyah göstergeyi açar; gerekirse kilitli ekranı bir kez aydınlatmayı ister. Telefon kilidi çözülmüşse yalnızca ses duyulur, ana uygulama açılmaz. Telefon şarjdayken sonradan kilitlenirse gösterge aynı şekilde açılır; sonraki gerçek kilit döngülerinde yeniden gösterilir.
- Gösterge sadece siyah zemin, tam merkezde tek yeşil çember ve canlı şarj yüzdesidir. Küpler, kareler, desen ve diğer çizimler kaldırılmıştır.
- Şarj söküldüğünde, kilit açıldığında, ekran kapandığında veya göstergeye dokunulduğunda gösterge kapanır. Doğal ekran zaman aşımından sonra ekran tekrar zorla uyandırılmaz; bir sonraki kilitli ekran açılışında gösterge gelebilir. Yeni kablo bağlantısı veya kullanıcı tarafından yapılan yeni kilit döngüsü yeni gösterge oturumudur. Mevcut duvar kâğıdı ve kilit değiştirilmez. Ekran sürekli açık tutulmaz.
- Sunucu, reklam, analiz, konum, hesap veya internet izni yoktur. Türkçe konuşma derleme sırasında Piper sinir ağı ve CC0 veri kümesine dayanan [Fahrettin ses modeli](https://huggingface.co/rhasspy/piper-voices/tree/main/tr/tr_TR/fahrettin/medium) ile üretilir, güçlendirilir ve WAV olarak APK'ya gömülür. Önceki ses modeli değiştirilmiştir. Bismillah için metin ayrıştırması olmadan doğrudan Türkçe IPA fonem kimlikleri sinir ağına gönderilir; son fonem H'dir ve ardından sesli harf yoktur. Telefonun medya ses ayarı değiştirilmez.
- Android'in pil, kablo ve kilit olaylarını dinler; sürekli sorgulama, sonsuz animasyon veya uyanık tutma kilidi yoktur. Pil yüzdesi değişmiyorsa yeniden çizilmez.
- Android 8.0 ve üstü; compile/target API 35. Android 14+ özel amaçlı foreground service kullanır. Android arka plan izleme servisini sistem arayüzünde gösterebilir. Zorla durdurma veya üretici pil kısıtlaması izlemeyi kesebilir; yeniden açmak gerekebilir.
- Üretici/Android sürümü arka plandan kilit ekranı etkinliği açılmasını veya ekranın aydınlatılmasını kısıtlayabilir. Bu durumda ses bildirimi çalışır; cihaz kilit koruması aşılmaz.

## Derleme

GitHub Actions, Java 17, Android SDK 35 araçları (AAPT2, D8, zipalign, apksigner) ve Python/Piper kullanır. Gradle/Maven bağımlılığı olmadan doğrudan APK oluşturur. Android Studio için ayrıca Gradle projesi sağlanır. Derlemeden önce çember ve ardışık kablo bağlantısı testleri çalışır; APK imzası, ses dosyaları ve internet izninin olmadığı doğrulanır.

Yerel Linux derlemesi:

```sh
sudo apt-get install ffmpeg
python3 -m pip install piper-tts==1.3.0
bash tools/generate-audio.sh
bash tools/build-apk.sh
```

APK konumu: `100.apk`. Android Studio/Gradle ile alternatif derleme: `gradle :app:assembleDebug`. Test imzaları farklı derlemelerde değişebilir; eski APK üzerine yüklenemezse kaldırıp tekrar yüklemek gerekir.
