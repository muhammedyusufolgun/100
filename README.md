# %100 – Android pil şarj göstergesi (v2.1)

- Kurulumdan sonra uygulamayı bir kez açın; üstte gösterme ve arka planda çalışma iznini onaylayın. Android yeni kurulan uygulamanın ilk açılıştan önce kendi kendine çalışmasına izin vermez. Daha sonra ana pencereyi son kullanılan uygulamalardan yukarı kaydırabilirsiniz, hizmet ayrı Android sürecinde çalışmaya devam eder. Kablo olaylarında izin ekranı açılmaz.
- İzleme servisi ayrı `:monitor` sürecindedir, `stopWithTask=false` ve `START_STICKY` kullanır. Kilit ekranı etkinliği aynı monitor sürecinde ve ayrı, son kullanılanlardan gizli görevde çalışır. Etkinleştirme bilgisi cihaz korumalı yerel depoda saklanır; yeniden başlatma ve güncelleme sonrası geri yüklenir.
- Her yeni şarj bağlantısında **Bismillah**, pil ilk kez %100 olduğunda **Elhamdülillah. Şarj yüzde yüz.** der. Kablo çıkarılıp tekrar takılınca yeni oturum başlar. Android 13 ve üzeri platform korumalı sistem yayınları için açık alıcı kaydı kullanılır. Üçüncü taraf uygulamalar bu sistem yayınlarını gönderemez. Doğrudan bağlantı/çıkarma olayları ve gerçek pil seviyesi birlikte kullanılır; çift bildirim ve eski pil verileri oturumu çoğaltmaz.
- Telefon zaten kilitliyse, her yeni kablo bağlantısı kilidi çözmeden siyah göstergeyi açar; gerekirse kilitli ekranı bir kez aydınlatmayı ister. Telefon kilidi çözülmüşse yalnızca ses duyulur, ana uygulama açılmaz. Telefon şarjdayken sonradan kilitlenirse gösterge aynı şekilde açılır; sonraki gerçek kilit döngülerinde yeniden gösterilir.
- Gösterge sadece siyah zemin, tam merkezde tek özelleştirilebilir renkli çember (varsayılan bayrak kırmızısı) ve canlı şarj yüzdesidir. Küpler, kareler, başlık ve diğer yazılar yoktur. Kilit ekranı penceresi oluşturulmadan tam ekran kontrolcüsüne erişilmesinden kaynaklanan çökme giderilmiştir. Açılışta ve yüzde değiştiğinde yalnızca 420 ms süren tek çember animasyonu kullanılır.
- Şarj söküldüğünde, kilit açıldığında, ekran kapandığında veya göstergeye dokunulduğunda gösterge kapanır. Doğal ekran zaman aşımından sonra ekran tekrar zorla uyandırılmaz; bir sonraki kilitli ekran açılışında gösterge gelebilir. Yeni kablo bağlantısı veya kullanıcı tarafından yapılan yeni kilit döngüsü yeni gösterge oturumudur. Mevcut duvar kâğıdı ve kilit değiştirilmez. Ekran sürekli açık tutulmaz.
- Sunucu, reklam, analiz, konum, hesap veya internet izni yoktur. Türkçe konuşma derleme sırasında Piper sinir ağı ve CC0 veri kümesine dayanan [Fahrettin ses modeli](https://huggingface.co/rhasspy/piper-voices/tree/main/tr/tr_TR/fahrettin/medium) ile üretilir, güçlendirilir ve WAV olarak APK'ya gömülür. Önceki ses modeli değiştirilmiştir. Bismillah için metin ayrıştırması olmadan doğrudan Türkçe IPA fonem kimlikleri sinir ağına gönderilir; son fonem H'dir ve ardından sesli harf yoktur. Telefonun medya ses ayarı değiştirilmez.
- Android'in pil, kablo ve kilit olaylarını dinler; sürekli sorgulama, sonsuz animasyon veya sürekli uyanık tutma yoktur. Kısa geçiş için en fazla 4 saniye ve ses oynatıldığı süre boyunca CPU uyanık tutulabilir. Pil yüzdesi değişmiyorsa yeniden çizilmez.
- Android 8.0 ve üstü; compile/target API 35. Android 14+ özel amaçlı foreground service kullanır. Android arka plan izleme servisini sistem arayüzünde gösterebilir. Zorla durdurma veya üreticinin tüm uygulama süreçlerini sonlandırması izlemeyi kesebilir; yeniden açmak gerekebilir. Samsung cihazda gerekirse Ayarlar > Uygulamalar > %100 > Pil > Kısıtlanmamış ve Pil > Arka plan kullanım sınırları > Asla uykuya alınmayacak uygulamalar listesine ekleyin.
- Üretici/Android sürümü arka plandan kilit ekranı etkinliği açılmasını veya ekranın aydınlatılmasını kısıtlayabilir. Bu durumda ses bildirimi çalışır; cihaz kilit koruması aşılmaz.

## Gizli seslendirme ayarları (v2.1)

Metin Girişli uygulama bağımsız `com.olgun.yuz.metin` paketine sahiptir; eski `com.olgun.yuz` uygulamasını güncellemez. Ayarları ve izinleri birbirinden ayrıdır. İki uygulama da arka planda etkinleştirilirse ikisi de şarj olaylarına tepki verebilir. Ayar ekranı klavye görünürken kullanılabilir alana göre küçülür ve kaydırılabilir.

Ana uygulamada çembere beş saniye basılı tutun; imza ve iki ayrı dört satırlık metin alanı açılır. Kaydet ile ikisi birlikte kaydedilir ve seçilen renkteki göstergeye dönülür. Siyah hariç 20 renk arasından seçim yapılır; varsayılan bayrak kırmızısıdır. Seçilen renk hem ana ekranda hem kilit ekranında kalıcı olarak uygulanır; uygulama ikonu bayrak kırmızısı kalır. Boş metin ilgili seslendirmeyi susturur. Varsayılan metinler önceki gömülü WAV seslerini kullanır. Özel metinler Android'in kurulu, çevrimdışı Türkçe TTS sesiyle okunur; Türkçe ses paketini önceden yükleyin. TTS motoru kullanılamazsa özel metin yerine yanlış bir metin okunmaz. Kilit ekranındaki normal dokunup kapatma davranışı değişmez.

## Derleme

GitHub Actions, Java 17, Android SDK 35 araçları (AAPT2, D8, zipalign, apksigner) ve Python/Piper kullanır. Gradle/Maven bağımlılığı olmadan doğrudan APK oluşturur. Android Studio için ayrıca Gradle projesi sağlanır. Derlemeden önce çember ve ardışık kablo bağlantısı testleri çalışır; APK imzası, ses dosyaları ve internet izninin olmadığı doğrulanır.

Yerel Linux derlemesi:

```sh
sudo apt-get install ffmpeg
python3 -m pip install piper-tts==1.3.0
bash tools/generate-audio.sh
bash tools/build-apk.sh
```

Gerçek cihazda/emülatörde çalışma döngüsü testleri için yalnızca ayrılmış test emülatöründe `bash tools/device-smoke-test.sh` çalıştırılabilir. Betik şarj durumunu simüle eder ve test PINi belirler; kişisel telefonda çalıştırmayın.

APK konumu: `%100-Metin.apk`. Android Studio/Gradle ile alternatif derleme: `gradle :app:assembleDebug`. Test imzaları farklı derlemelerde değişebilir; eski APK üzerine yüklenemezse kaldırıp tekrar yüklemek gerekir.
