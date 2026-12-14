# WolfTeam Sunucu Durumu

Son güncelleme: 10 Temmuz 2026 10:20

Bu dosya, yalnızca gözlem ve log ile doğrulanmış sonuçları “çözüldü” olarak işaretler. Tahmini paket byte'ları üretim düzeltmesi sayılmaz.

## Genel durum

| Alan | Durum | Son kanıt / not |
|---|---|---|
| İkinci ana silah ID kalıcılığı | Çözüldü | Silah unique ID'si yeniden girişte ekipman paketinden geri geliyor. |
| Silah genişletme kilidi | Çözüldü | `EquipListAck` içindeki doğrulanmış set flag'i, `weapon_slot_extensions` tablosundan yükleniyor. |
| Karakterin oyun içi item ID seçimi | Yeni düzeltme derlendi, test bekliyor | 0x1438 slot 8/10 seçimleri saklanıyor; CharInfo artık tüm envanteri değil yalnız aktif kırmızı/maviyi kurulu gönderiyor. |
| Güç slotu sahipliği | Veritabanında kalıcı, istemcide kilitli | `power_slots` ve 10050–10059 görünüm satırları mevcut; istemcinin gerçek kilit-state alanı henüz doğrulanmadı. |
| Güç slotu login replay denemesi | Başarısız | `logs18 - Kopya.txt`: 10 adet `0x1405` replay gönderildiği halde slotlar kilitli kaldı. Koddan kaldırılacak. |
| Güç eşyası ekipman ID'leri | Kısmen kalıcı | 24–33 ekipman alanları DB'de tutuluyor; kilitli slotlar nedeniyle kullanılabilirlik yok. |
| AI hedef takım | Yeni düzeltme derlendi, test bekliyor | logs15 byte 3'ün panelle 1/2 değiştiğini kanıtlıyor. Zorunlu dengeleme kaldırıldı; 1=mavi, 2=kırmızı isteği aynen korunuyor. |
| AI tür/zorluk | Bozuk | Mevcut kod yalnız isim/type byte'ını yansıtıyor; insan/kurt ve zorluk alanları doğrulanmış değil. |
| Satın alma bakiyesi | Yeni düzeltme hazır, dağıtım/test bekliyor | 0x1404: para türü 1=AP, 4=Gold doğrulandı; 2=WC bit değeri ilk WC testi bekliyor. Transaction ile düşüm eklendi. |
| Kanal/market bakiyeleri | Yeni düzeltme hazır, dağıtım/test bekliyor | Sabit 100000 kaldırıldı; kanal ve market DB bakiyesini okuyacak. |
| Ürün kullanım süresi | Yeni düzeltme hazır, dağıtım/test bekliyor | DB expiry ve ACK expiry aynı `şimdi + gün`; 0 gün 2099 kalıcı olacak. |
| EX kutu/set ödülü | Eksik | Kullanım ACK'i var; doğrulanmış ödül tablosu, tüketim ve sonuç paketi tamamlanmadı. |
| Market kataloğu | Eksik | Client kataloğu ile sunucudaki item ID/para/süre metadata'sı tek kaynak değil. |
| Dövme/pençe/özel kurt yeteneği | Bozuk / bağımlı | Ekipman görünümü var; güç-slot unlock state ve oyun içi özellik flag'leri doğrulanmadan etki oluşmuyor. |
| GP/tecrübe/rütbe | Ekonomi taşması durduruldu, gerçek ödül bekliyor | GAMEPOINTS isteğinin sabit 3000 Gold/2500 GP basması kaldırıldı. Tamamlanmış maç sonucu/formülü henüz eşlenmedi. |

## Tamamlanan değişiklikler

- Karakter seçimi, liste slot numarası yerine gerçek karakter item ID'sine dönüştürüldü.
- Karakter faction doğrulaması ve 0 HP oluşturan geçersiz/cross-faction ID koruması eklendi.
- İkinci ana silah ve ekipman unique ID kalıcılığı düzeltildi.
- Dört silah genişletme hakkı `weapon_slot_extensions` tablosunda kalıcı hale getirildi ve doğrulanmış ekipman flag'ine bağlandı.
- On güç eşyası alanı veritabanında 24–33 slotları olarak saklanıyor.
- Güç/silah voucher kopyalarını temizleyen, sahiplik tablolarından deterministik envanter görünümü üreten senkronizasyon eklendi.
- Lucky Box kullanım isteğine client'ın beklediği temel ACK eklendi; ancak ödül verme henüz tamamlanmadı.
- Minidump çıkarma, runtime PE yeniden kurma ve Ghidra yardımcı araçları eklendi.
- Başarısız login power-slot `0x1405` replay denemesi kaldırıldı.
- Satın alma fiyatı unsigned 32-bit olarak ayrıştırıldı; AP/Gold/WC için transaction tabanlı bakiye düşümü ve gerçek expiry eklendi.
- Kanal user-info paketindeki sabit 100000 Gold kaldırıldı.
- AI takımını zorunlu sırayla dağıtan kod kaldırıldı; `0x1674` byte 3 hedef takımı doğrudan kullanıyor.
- Karakter save parser'ı slot 8/10'u kabul ediyor, slot 9 aggregate bloğunu normal karakter sanmıyor ve cached envanteri kurulu karakter diye DB'ye kopyalamıyor.
- CharInfo yalnız aktif kırmızı/mavi loadout karakterlerini `Installing` listesine koyuyor.
- GAMEPOINTS isteğinin tekrarlandıkça sabit para/GP üretmesi kaldırıldı.
- AI ölüm olaylarında sentetik `user_id=0` ile kill_log/users güncellemesi ve null killer-slot çökmesi engellendi.
- Aynı item ID'li envanter satırları tek wire kaydında quantity olarak birleştirildi; Lucky Box duplicate unique çakışması kaldırıldı.
- `010_repair_character_install_slots.sql` mevcut veritabanına uygulandı: kullanıcı 1 için yalnız slot 8=30048 (mavi) ve slot 10=30071 (kırmızı) kaldı.
- Güncel PHP, XAMPP aktif dizinine dağıtıldı ve workspace kopyasıyla SHA-256 eşitliği doğrulandı.

## Yapılmakta olanlar

### 2026-07-10 logs19 bulguları ve uygulanan düzeltme

- `0x1438` paketindeki **slot 9**, normal karakter envanter slotu değil. Paket iki aktif karakter unique ID'sini taşıyor: logs19'da `30071` (kırmızı) ve `30048` (mavi).
- Sunucu artık bu iki değeri faction kontrolünden geçirip `character_loadout` kaynağına yazıyor. Ardından gelen `0x143A` UI indeksleri, geçerli item-ID loadout'u artık ezmiyor; yalnızca ACK alıyor. Bu, varsayılan/başka karakter/Installing görseli ile oyun modelinin ayrışmasını hedefleyen ana düzeltmedir.
- logs19'da C95 30 gün (`item 3125`) ve bıçak 7 gün (`item 2005`) veritabanına doğru `days` ile yazılıyor. Sorun item-list paketinin son alanına her kayıt için `1` yazmasıydı. Bu alan süreli eşyada **kalan gün** olarak düzenlendi; permanent/stackable eşyada quantity korunuyor.
- AI istekleri logs19'da `05 00 01 01` ve `06 01 01 01`: dördüncü byte `1` ile istenen takım kaydedildi. Eski çalışan binary, `+1 compensation OFF` ile slot 1'i istemcide slot 2 mavi, slot 2'yi ise slot 3 kırmızı olarak render ettiriyordu. Yeni binary, istemcinin `serverSlot + 1` kuralına göre mavi için tek, kırmızı için çift server slot kullanıyor (`+1 compensation ON`); takım isteği artık sıra/alternasyonla değiştirilmiyor.
- `wolfdump2.DMP` alındı ve geçerli `Wolfteam.bin`/`ServerDir.dll` modülleri doğrulandı. Power-slot unlock state alanı henüz onaylanmadı; doğrulanmamış byte gönderilmeyecek.
- Açık/kapalı power-slot dump'larından runtime modül image diff'i alındı: `ServerDir.dll` değişmiyor; `Wolfteam.bin` farkları oyun/heap ve DirectX runtime nesnelerine ait geniş veri blokları. Tek başına bu dump çifti, login entitlement byte'ını güvenli olarak tanımlamaya yetmiyor.

1. Güç-slot account-state alanını kontrollü açık/kapalı dump farkından doğrulamak.
2. AI insan/kurt ve kolay/normal/zor alanlarını dört etiketli istekten ve Ghidra handler'ından eşlemek.
3. Satın alma düzeltmesini XAMPP PHP'ye dağıtıp Gold/AP/WC ve 1/30 günlük ürünlerle test etmek.
4. Karakter iki-faction seçimini ayrı oturumlarda test etmek.
5. Maç sonucundan gerçek GP/gold/kill/death üretmek ve rütbe eşiklerini client verisinden çıkarmak.
6. EX kutu ödül tablosu, tüketim transaction'ı ve sonuç/T TAKE paketini doğrulamak.

## Tespit edilen teknik nedenler

### Güç slotları

- `power_slots` sahipliği doğru kaydediliyor.
- 10050–10059 inventory satırı markette “Possessing” görünümünü sağlıyor, fakat tek başına ekipman kilidini açmıyor.
- Login sonrasında sahte satın alma ACK'i göndermek de kilidi açmıyor. Bu, satın alma sırasında client'ın başka bir state/handler güncellediğini gösteriyor.
- `0x1327` gövdesi kanıtlanmış power bitmask değildir; rastgele non-zero veri S01 yetki hatasına yol açtığı için kullanılmayacak.

### AI

- Son istekte örnek payload'lar `05 00 01 01`, `06 01 01 01`, `05 03 01 01` ile başlıyor.
- Mevcut kod byte 3'ü takım sanıyor; loglarda hep `1`. Zorunlu alternasyon sunucu içindeki takımı değiştiriyor olsa da client bot nesnesi kırmızı olarak oluşturuluyor.
- Hedef koltuk/takım muhtemelen client-local slot kodlamasından türetiliyor; gerçek handler doğrulanmadan sabit parite uygulanmayacak.

### Karakter Installing sorunu

- `0x1438` kaydında slot 9/10 normal karakter slotu değil, aggregate/cache blokları gibi davranıyor.
- Mevcut parser bu blokları atlayıp kalan kayıtları normal slot gibi yeniden yazıyor; seçim değişiminden sonra birden fazla karakterin `Installing` görünmesine bu tutarsız state neden oluyor.

### Para ve süre

- Satın alma fiyatı request içinde 32-bit little-endian alandır; mevcut `short` taşma yapıyor.
- Satın alma hiçbir bakiyeyi düşmüyor.
- PHP `additem` her ürünü `permanent` kaydediyor.
- Süreli ürün ACK'i `şimdi` zamanını expiry olarak gönderiyor; gerçek bitiş zamanı `şimdi + gün` olmalı.
- Kanal kullanıcı paketi sabit gold gönderdiği için DB bakiyesi ile ekranlar arasında fark oluşuyor.
- Yeni transaction şimdilik client'ın gönderdiği fiyatı kullanıyor. Market fiyat kataloğu sunucu tarafına çıkarılana kadar bu anti-hile açısından nihai değildir; normal client testi için tutarlıdır.

### Tecrübe ve rütbe

- Eski `GamePointsAck`, istek her geldiğinde DB'ye koşulsuz 3000 Gold ve 2500 GP ekliyordu.
- Bu koşulsuz mutasyon kaldırıldı; sonuç ekranı şimdilik mevcut toplamları ve sıfır yeni ödülü döndürüyor.
- Gerçek ödül ve level güncellemesi için bir maçın süre/sonuç ekranına kadar tamamlanması ve `0x1632/0x1633` kesitinin kaydedilmesi gerekiyor.

## Kullanıcıdan gerekecek kontrollü testler

Kod derlendikten sonra her test ayrı log dosyasında yapılmalı:

1. **AI eşleme:** yalnız bir bot ekleyerek dört ayrı test: `KIRMIZI-İNSAN-KOLAY`, `MAVİ-İNSAN-KOLAY`, `KIRMIZI-KURT-ZOR`, `MAVİ-KURT-ZOR`. Her testte hangi panel/satırın tıklandığı log adıyla belirtilmeli.
2. **Güç state dump:** aynı hesap ve aynı envanter ekranında yalnız Power Slot 2 farkıyla iki dump: satın alır almaz açıkken ve yeniden girişte kilitliyken. Başka item/menü değişikliği yapılmamalı.
3. **Para/süre:** bir Gold, bir AP ve varsa bir WC ürünü satın al; ürün adı, ekrandaki fiyat ve seçilen gün sayısını log adıyla belirt.
4. **Karakter:** önce yalnız kırmızı karakteri değiştirip çık; sonra ayrı oturumda yalnız maviyi değiştir. Her oturum ayrı log olmalı.

## İlgili dosyalar

- Sunucu yönlendirme: `WTServer/GameServer.java`
- Satın alma: `WTServer/server/BuyItemAck.java`
- Veritabanı istemcisi: `WTServer/database/Users.java`
- PHP API: `htdocs/wolfteam/users.php`
- Kanal bakiye paketi: `WTServer/server/channel/UserInfoAck.java`
- Maç ödülü: `WTServer/server/GamePointsAck.java`
- SQL migrasyonları: `migrations/`
- Uygulanan son migrasyon: `migrations/010_repair_character_install_slots.sql`
- Son incelenen log: `WTServer/logs18 - Kopya.txt`
