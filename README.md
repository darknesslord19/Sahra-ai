# Sahra

Telefonda yüzen, Türkçe sesli ve yazılı komut alan robot asistan.

## Beyin ve bellek

Sahra son aramayı, çıkan sonuçları ve girdiği siteyi 10 dakika aklında tutar: "Chrome'da Trendyol ara" → "aç gir" → "sonraki siteye gir" → "ikinci siteye gir". "X sitesine gir" arayıp doğrudan girer; "trendyol nokta com'a gir" adresi açar. Adı alan adıyla birebir eşleşen siteler öğrenilir ve sonraki sefer aramadan açılır ("yanlış site" derseniz silinir; **Yetenekler → Beyin ve bellek** bölümünden kapatılıp temizlenebilir). Sonuca girmek için ekran kontrolü gerekir ve Chrome üzerinde çalışır. Bağlantılar telefonda işlenir; yapay zekâya ya da yedeğe gönderilmez.

## Arkada dinleme

Ana ekrandaki **Dokununca dinle / Arkada dinle** seçimi, bildirimdeki düğme ya da "arkada dinle" / "dokununca dinle" sözleri.

## Kumanda (odak) modu

Sahra bir uygulama, site ya da afiş açınca (veya "kumanda modu" deyince) kısa komutlar o ekrana uygulanır:
"afiş ilerle", "önceki", "alta geç", "aç", "geri", "kaydır", "oynat", "durdur", "sesi aç/kıs", "ileri sar", "tam ekran",
"kategoriler", "... kategorisini aç". Seçili afişin çevresine yeşil çerçeve çizilir. "Kumandayı kapat" ya da "ana ekrana dön" ile biter.
"Arkada dinle" açıkken bu sözlerin çoğu ad söylenmeden alınır (kapatılabilir). Film sesi komut sanılabilir; ileri sarma ve
tam ekran her oynatıcıda çalışmaz.

## Müzik ve dans

Müzik çalarken robot dans eder (iki görünümde de), şarkı adını gözlerinde gösterir ve ekranda efekt oynatır: hareketli şarkıda notalar,
ağır şarkıda kalpler, arabesk ve duygusal şarkıda yavaşça düşen kırık kalpler. Üçü ayrı ayrı açılıp kapanır (ayarlar ya da
"dansı kapat", "şarkı adını kapat", "müzik efektini kapat", "dans et"). Şarkı adı için bildirim erişimi gerekir.

**Müzik modu** (ayrı anahtar, varsayılan kapalı; "müzik modunu aç/kapat"): müzik çalarken robot ekranda süzülür, zıplaya zıplaya gezer, arada tam tur döner; Sahra 1 tüm pozlarını (el-kol hareketleri), hareketlerini ve gözlerini sırayla gösterir, arada baş sallayıp "rap yapar" gibi ritimli el-kol hareketleri yapar; ekranda bir noktadan diğerine kayarak yer değiştirir. Robota dokununca 20 sn durur ve eski yerine döner. **Mod 2 – ritme göre** (ayrı anahtar; "ritim modunu aç", "müzik modu 2" / "müzik modu 1"): telefonun ses çıkışının bas seviyesinden (Visualizer, mikrofon izni) vuruş bulunur; her vuruşta yeni bir el-kol pozu, vuruşla zıplama ve ölçek vuruşu, 8 vuruşta bir tam dönüş, 8 vuruşta bir yeni noktaya kayma olur. Hiçbir ses kaydedilmez ya da gönderilmez. Vuruş bulunamazsa ya da cihaz izin vermezse Mod 1'e döner. Karmaşık müzikte vuruş kaçabilir.

**Mod 3 – serbest stil** (ayrı anahtar; "müzik modu 3", "disko modunu aç"): Mod 2'ye ek olarak köşeye fırlama, daire, sekiz ve sarmal rotalar; arada vuruşla çakan disko ışıkları ve konfeti (yaklaşık 14 sn aralıkla). Mod 1'e dönmek için "müzik modu 1".

**Başlamadan önce sor** (açık/kapalı, varsayılan açık; "dans için sor" / "sormadan dans et"): müzik başlayınca Sahra "Dans edeyim mi?" diye sorar; evet demeden dans etmez. Cevap vermezseniz o şarkıda dans etmez.
Tür bilgisi çoğu zaman gelmez; hız ve efekt ad ve albümdeki kelimelerden tahmin edilir. Ritme birebir uymaz. Şarkı sözü gösterilmez.

## Ekran analizi ve uygulama hafızası

"bu ekranı analiz et", "bu uygulama nedir", "paket adı ne", "bu uygulamada neler yapabilirim", "bu uygulamayı unut".
Sahra uygulama adını, paket adını, amacını, düğmelerin ne yaptığını ve kaydırılabilir alanları söyler. Ekrana bakan komutlarda
(kaydır, tıkla, oku, kumanda) uygulamanın düğme adlarını ve kaydırmanın hangi yolla işlediğini telefonda hatırlar.
Bankacılık, şifre ve doğrulama uygulamaları incelenmez; şifre alanları ve yazı kutusu içerikleri okunmaz; film adı gibi içerik kaydedilmez.
Düğme açıklamaları adından tahmindir, her zaman doğru olmayabilir.

## Hafıza ve profil

- "film zamanı deyince YouTube aç": onay sorar, "evet" derseniz öğrenir
- Bilinmeyen bir sözün ardından doğru komutu söylerseniz ikisini bağlamayı teklif eder
- "neler öğrendin", "son öğrendiğini unut", "öğrendiklerini unut", "tekrar yap"
- Komut geçmişi, ses tanıma ilk seçeneği anlaşılmadığında karar vermek için kullanılır

Kurallara dayanır, yapay zekâ modeli değildir. Mesaj gönderme, yazma, form doldurma ve silme komutları bir söze bağlanamaz.
Öğrenilenler ve geçmiş yalnızca telefonda durur; JSON yedeğine ve yapay zekâya gitmez.

## Ekrandan film ve video seçme

Başka bir uygulama ya da site açıkken (ekran kontrolü izni gerekir):

- "ilk filmi aç", "ikinci filmi oynat", "3. afişe tıkla", "sondaki filmi aç", "rastgele bir film aç"
- "ordaki bir filmi oynat": ekrandaki ilk afişi açar
- "<film adı> aç" ya da "<film adı> filmini aç": adı ekranda görünen öğeyi açar
- "oynat": sayfadaki "Oynat" / "İzle" düğmesine dokunur; bulamazsa medya oynat tuşu gönderir

Yalnızca ekranda görünenler seçilir; gerekirse "aşağı kaydır" deyin. Afişler boyut ve görsel bilgisinden tahmin edildiği için
bazı uygulamalarda bulunamayabilir ya da büyük bir reklam afiş sanılabilir ("geri" deyin). Oynatıcı düğmesine adını vermiyorsa "oynat" çalışmayabilir.
YouTube araması için "YouTube'da ... aç" deyin. Sahra ya da ana ekran öndeyken "... filmi aç" eskisi gibi YouTube'da arar.

## Kayıt formu doldurma

**Yetenekler → Kayıt bilgilerim** bölümüne ad, soyad, e-posta, kullanıcı adı, telefon ve şifrenizi kaydedin. Kayıt sayfasında "formu doldur" deyin: Sahra site adını söyleyip onay ister, tanıdığı boş kutuları (şifre ve tekrarı dahil) doldurur; kayıt düğmesine siz basarsınız. Kart, kimlik ve doğrulama kodu kutuları, şifre değiştirme formları, banka sayfaları ve kilitli ekran doldurulmaz. Bilgiler yalnızca telefonda durur, yedeğe ve yapay zekâya gitmez; şifre Android Anahtar Deposu anahtarıyla şifrelenir. Ekran kontrolü gerekir. Onaydaki site adını kontrol edin: Sahra sitenin sahte olup olmadığını anlayamaz.

## Sahra 1 ve dokunma tepkileri

- Robot görünümü bölümünde iki seçenek vardır: **Sahra** (varsayılan, ilk görünüm) ve **Sahra 1** (elli 3B gövde). Sahra 1 ayarları: 20 hazır karışım, 30 el-kol pozu ve "Otomatik", göz ifadeleri, ağız, 17 gövde hareketi, dönüş ve bakış yönü, hız, elleri gizleme. Telefonda 3B çizim açılamazsa uygulama Sahra'ya döner. `robot1.html` dosyası `araclar/sahra1/kur.py` ile üretilir.
- İki görünümde de: tutup daire çizerek çevirince başı döner ve bunu söyler; sallama, taşıma, bırakma ve art arda dokunmaya tepki verir. Tek dokunuş yine dinler, basılı tutma ayarları açar. Tepkiler ve sesleri "Dokunma tepkileri" bölümünden kapatılabilir.

## Ad ve hitap

"Ad ve hitap" bölümünden asistanın size nasıl sesleneceğini ve asistanın adını değiştirebilirsiniz. Ad tek sözcük ve 2-15 harf olmalıdır; komut sözcükleri kabul edilmez. Sesle uyandırma yalnızca yeni adı bekler; yazılı komutta "Sahra" da kabul edilir. Telefondaki uygulama simgesinin adı Sahra olarak kalır. Telefonda uyandırma modeli her adı aynı doğrulukta tanımayabilir.

## Güzel sözler

Ana ekrandaki "Boştayken gözlerde yazı" bölümünden kendi SQLite dosyanızı yükleyebilirsiniz (`kategoriler(ID, KatAdi)` ve `sozler(ID, KatId, Soz)` tabloları). Dosya depoya ya da APK'ya girmez, yalnızca telefonda saklanır.

- Cuma mesajları ile Anne ve Anneler Günü kategorileri alınmaz; tekrar eden sözler bir kez alınır.
- Her kategori için aç-kapat anahtarı vardır. "Karışık" açıkken sözler rastgele, kapalıyken sırayla gelir.
- Robot boştayken gözlerinde 90 karaktere kadar sözler kayar; sıklık seyrek (5 dk), normal (2 dk) ya da sık (30 sn).
- Komutlar: "güzel söz söyle", "rastgele söz", "komik söz söyle", "romantik söz" gibi. Adıyla istenen kategori kapalı olsa da okunur.
- Kutuya kendi sözlerinizi yazdıysanız onlar dosyanın önüne geçer.

## Kenar ışığı

Varsayılan **Orijinal ışık**tır (yeşil nefes, dinlerken gökkuşağı). **Robot → Kenar ışığı** bölümünden 10 renkten bir ya da birkaçını seçin. Yanma şekli (nefes, yanıp sönme, kalp atışı, dönen renkler, sabit), hız, en parlak ve en sönük hâl, yayılma, göz rengi ve dinlerken kullanılacak renkler ayarlanabilir. Işık sürekli hareket ettiği için sabit ışığa göre biraz daha fazla pil kullanabilir.

## APK
**Releases** bölümünden en son `Sahra.apk` dosyasını indirin.

APK, `imza/` klasöründeki Android **testkey** ile imzalanır; yeni sürümler eskisinin üstüne kurulur.

Dikkat: testkey herkese açık bir anahtardır, imza APK'nın kimden geldiğini kanıtlamaz. Sahra'yı yalnızca bu deponun Releases bölümünden kurun.

## İlk kurulum
1. Mikrofon ve "diğer uygulamaların üstünde göster" izinlerini verin.
2. Ekranı okuma ve yazma için erişilebilirlik iznini açın.
3. "Sahra'yı başlat" düğmesine basın, robota dokunup konuşun.

## Kendi komutların ve yedek
Uygulamadaki "Kendi komutlarım" bölümünden komut ekleyin. Komutlar ve ayarlar İndirilenler/Sahra/sahra-yedek.json dosyasına yedeklenir (Android 10+).

## Yetenekler (0.2)
Ayar ekranında her satır alttan açılan bir panel getirir.

- Alarm, zamanlayıcı, hatırlatma; onaylı arama
- Fener, kamera, parlaklık, yol tarifi, ayar ekranları
- Arka planda kalma yardımı
- Sabah özeti, seçili uygulamaların bildirimleri, sesli not, çeviri, araba modu
- İsteğe bağlı: serbest cümle anlama, sohbet hafızası, çevrimiçi ses (Gemini)
- İsteğe bağlı: yerel ses sunucusu (Termux + Seslen-TTS, `araclar/seslen-sunucu/`; tek dosyalık kurulum: `sahra-ses-kur.sh`, `python3 araclar/seslen-sunucu/paketle.py` ile üretilir): metin telefondan çıkmaz, yalnızca 127.0.0.1 kabul edilir, kapalıysa telefon sesine döner. Gerçek modelle henüz denenmedi; sesler yapay zekâ üretimidir (kod MIT, model CC BY-SA 4.0).
- Deneysel: "Sahra" adını telefonda tanıma. Vosk kitaplığı ve vosk-model-small-tr-0.3 modeli (Apache 2.0); model uygulama içinden indirilir.

İkonlar `araclar/ikonlar.py` ile üretilir.

## Gizlilik
- Gemini'ye yalnızca ilgili metin gider. Anahtarı koda, depoya ya da APK'ya koymayın; yedeğe de girmez.
- Rehber, bildirim, not ve ekran yazıları Gemini'ye gönderilmez. Metni siz "çevir" ya da "sor" diyerek verirseniz o metin gider.
- Arama onaysız yapılmaz. Banka uygulamaları ve kod içeren bildirimler kural dayalı süzgeçle atlanır; süzgeç her biçimi garanti edemez.

## Durum
Komutlar telefonda hazır kalıplarla anlaşılır. İnternetsiz ses tanıma, telefonun Türkçe çevrimdışı dil desteğine bağlıdır.

## Uygulama içi kumanda (v0.2.25)
- Analiz artık adı olmayan simge düğmelerini de bulur ("simge sağ üst" gibi yerleriyle) ve işlevini çıkaramadığı düğmeleri adıyla sayar.
- Kumanda modunda: "ara kedi videoları", "arama kutusuna X yaz", "X diye ara" uygulamanın kendi arama kutusuna yazıp aratır (gerekirse önce arama düğmesine dokunur); "30 saniye ileri sar", "on saniye geri", "bir dakika ileri al" video alanının iki yanına art arda dokunarak sarar (çift dokunuş = 10 sn).
- Güvenlik: bir şey çalarken (video, müzik) adsız kumanda sözleri kapanır; "geri", "ana ekran", "çık" ve "ara" adsız hiçbir zaman çalışmaz. Böylece videonun sesi mikrofona karışıp uygulamayı kapatamaz.
- Yazı kutusu ve düğme komutları (kumanda modu kapalıyken de öndeki uygulamada çalışır): "adres kutusuna dokun" / "adres gir" / "kutuya dokun" kutuya odaklanır; "kutuya film sitesi yaz", "google.com yaz ve git" yazar (ve gönderir); "gönder butonuna bas", "git tuşuna bas", "sağ üst simgesine dokun" düğmeye basar. Gönder/git/ara için önce adı olan düğme, sonra klavyenin gönder tuşu, sonra yazı kutusunun aynı satırında sağındaki adsız ikon denenir. "Yaz" kutuya önceden dokunulmamış olsa da en uygun kutuyu kendisi seçer.
- Analizden sonra Sahra o uygulamada kumanda modunda kalır (siz "çık" ya da "ana ekran" diyene kadar): girilecek yerleri (yazı kutusu ipucu ve yeri, içerik değil) ve gönder ikonunun yerini uygulama başına hatırlar.
- Bir kutuya yazdıktan sonra 3 dk içinde "git", "aç", "ara", "gönder" demek o kutunun gönder/git ikonuna basar (adlı düğme, hatırlanan ikon, aynı satırdaki sağ ikon, klavye gönder tuşu sırasıyla). Video çalmıyorsa bu sözler adsız da kabul edilir.

## Numaralı ızgara ve ekranı anlama (v0.2.28)
- "Ekranı numarala": öndeki uygulamadaki her dokunulabilir öğenin ve yazı kutusunun üstüne yeşil numara rozeti çıkar (adsız ikonlar dahil, şifre alanları hariç; bankacılık/güvenlik uygulamalarında kapalı). "7'ye dokun", "3'e film sitesi yaz", "3'e film sitesi yaz ve git" ile kullanılır. Uygulama değişince ya da "numaraları kapat" denince kalkar.
- "Izgarayı aç": ekran A–F × 1–12 hücreye bölünür; "C4'e dokun" o hücrenin ortasına dokunur. Erişilebilirliğe hiçbir şey göstermeyen uygulamalarda da çalışır.
- Ekranı yapay zekâyla anla (varsayılan kapalı): hiçbir kalıba uymayan söz, ekrandaki düğme adlarıyla Gemini'ye sorulur (yazılan içerik, şifre alanları ve hassas uygulamalar gönderilmez); gelen eylem "şunu yapayım mı?" diye sorularak uygulanır. Silme, ödeme, gönderme gibi öğelerde onay her zaman istenir.

## Sese uyarlanma (v0.2.30)
Ses tanıma komutu bozarsa ("ekranın numarala", "ekran numarala", "bu ekranı analizet") ve komut hiçbir yerde tanınmıyorsa, bilinen komut sözlüğündeki en yakın (düzenleme uzaklığı küçük, tek aday) komuta çevrilir ve sizin söyleyişiniz onaylı-öğrenme hafızasına yazılır; bir dahaki sefere doğrudan anlaşılır. Sözlükte mesaj gönderme, arama, silme gibi riskli komut yoktur. Ses tanımanın birinci seçeneği tanınmıyorsa tanınan diğer seçenek alınır. Ayarlarda "Sesime uyarlan" anahtarı vardır (varsayılan açık); öğrenilenler "neler öğrendin" ile görülür, "son öğrendiğini unut" ile silinir; yalnızca telefonda durur.
