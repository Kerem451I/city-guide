package com.cityguide.server

import java.io.File
import java.time.LocalDate

/** Password of all the ready-made users: ayse, mehmet, zeynep. */
private const val DEMO_PASSWORD = "123456"

/** One ready-made place, the index of its owner in the user list, and its reviews. */
private class Seed(
    val owner: Int,
    val place: PlaceInput,
    val reviews: List<Triple<Int, Int, String>>, // (user index, rating, comment)
)

/**
 * Fills an empty database with users, places, events and reviews around Antalya.
 * To start over, stop the server, delete the server/data folder and run the server again.
 */
fun seedIfEmpty(repository: Repository, photoFolder: File) {
    if (repository.allPlaces().isNotEmpty()) return

    val userIds = listOf("ayse", "mehmet", "zeynep").map { repository.createUser(it, DEMO_PASSWORD)!! }

    for (seed in seeds()) {
        // The sample photos are packed inside the server; copy them next to the uploaded ones.
        val photos = seed.place.photos.filter { copySeedPhoto(it, photoFolder) }
        val placeId = repository.createPlace(userIds[seed.owner], seed.place.copy(photos = photos))
        for ((user, rating, comment) in seed.reviews) {
            repository.saveReview(placeId, userIds[user], ReviewInput(rating, comment))
        }
    }
    // Two favourites for ayse, so the Saved screen is not empty in the demo.
    repository.allPlaces().take(2).forEach { repository.addFavorite(userIds[0], it.id) }
}

private fun copySeedPhoto(name: String, photoFolder: File): Boolean {
    val source = object {}.javaClass.getResourceAsStream("/seed_photos/$name") ?: return false
    source.use { input -> File(photoFolder, name).outputStream().use { input.copyTo(it) } }
    return true
}

/** Event dates are counted from today, so the events are always in the future after a reset. */
private fun inDays(days: Long, time: String) = "${LocalDate.now().plusDays(days)}T$time"

private fun seeds() = listOf(
    // ---------- Real sights of Antalya ----------
    Seed(
        0,
        PlaceInput(
            name = "Hadrian Kapısı (Üçkapılar)", category = "HISTORY",
            description = "Roma İmparatoru Hadrianus'un MS 130'daki ziyareti onuruna yapılan üç kemerli kapı. Kaleiçi'nin en bilinen girişi.",
            address = "Barbaros Mah., Atatürk Cad., Muratpaşa", hours = "Her zaman açık",
            lat = 36.8853, lng = 30.7085, photos = listOf("hadrian_1.jpg", "hadrian_2.jpg"),
        ),
        listOf(Triple(1, 5, "Akşam ışıklandırması çok güzel."), Triple(2, 4, "Fotoğraf için sabah erken gidin.")),
    ),
    Seed(
        1,
        PlaceInput(
            name = "Aşağı Düden Şelalesi", category = "NATURE",
            description = "Yaklaşık 40 metre yükseklikten doğrudan Akdeniz'e dökülen şelale. Yanındaki parkta yürüyüş yolu ve seyir terasları var.",
            address = "Çağlayan Mah., Lara Cad., Muratpaşa", hours = "Her zaman açık",
            lat = 36.8509, lng = 30.7833, photos = listOf("duden_1.jpg", "duden_2.jpg"),
        ),
        listOf(Triple(0, 5, "Manzara muhteşem!"), Triple(2, 5, "Tekne turuyla denizden de görün.")),
    ),
    Seed(
        2,
        PlaceInput(
            name = "Hıdırlık Kulesi", category = "HISTORY",
            description = "Kaleiçi'nin deniz tarafında, Roma döneminden kalma 14 metrelik yuvarlak kule. Gün batımı için güzel bir nokta.",
            address = "Kılınçarslan Mah., Hıdırlık Sok., Muratpaşa", hours = "Dışarıdan her zaman görülebilir",
            lat = 36.8813, lng = 30.7037, photos = listOf("hidirlik_1.jpg"),
        ),
        listOf(Triple(0, 4, "Gün batımı harika.")),
    ),
    Seed(
        0,
        PlaceInput(
            name = "Yivli Minare", category = "HISTORY",
            description = "13. yüzyıldan kalma Selçuklu minaresi. Yivli gövdesiyle şehrin simgelerinden biri.",
            address = "Selçuk Mah., Kaleiçi, Muratpaşa", hours = "Dışarıdan her zaman görülebilir",
            lat = 36.8865, lng = 30.7046, photos = listOf("yivli_1.jpg"),
        ),
        listOf(Triple(1, 4, "Kaleiçi turuna buradan başlayın.")),
    ),
    Seed(
        1,
        PlaceInput(
            name = "Karaalioğlu Parkı", category = "NATURE",
            description = "Falezlerin üzerinde, deniz manzaralı büyük şehir parkı. Yürüyüş ve piknik için ideal.",
            address = "Haşimişcan Mah., Muratpaşa", hours = "Her zaman açık",
            lat = 36.8797, lng = 30.7048, photos = listOf("karaalioglu_1.jpg"),
        ),
        listOf(Triple(0, 5, "Şehrin ortasında nefes alacak yer."), Triple(2, 4, "Hafta sonu biraz kalabalık.")),
    ),
    Seed(
        2,
        PlaceInput(
            name = "Konyaaltı Plajı", category = "NATURE",
            description = "Beydağları manzaralı, kilometrelerce uzanan çakıl plaj. Yanında bisiklet yolu ve kafeler var.",
            address = "Akdeniz Bulvarı, Konyaaltı", hours = "Her zaman açık",
            lat = 36.8648, lng = 30.6449, photos = listOf("konyaalti_1.jpg"),
        ),
        listOf(Triple(1, 5, "Deniz çok temiz, deniz ayakkabısı getirin.")),
    ),
    Seed(
        1,
        PlaceInput(
            name = "Perge Antik Kenti", category = "HISTORY",
            description = "Stadyumu, sütunlu caddesi ve hamamlarıyla Pamfilya'nın önemli antik kentlerinden biri.",
            address = "Aksu, Antalya", hours = "08:30 - 17:30",
            lat = 36.9612, lng = 30.8540, photos = listOf("perge_1.jpg"),
        ),
        listOf(Triple(0, 5, "En az iki saat ayırın."), Triple(2, 4, "Yazın su almayı unutmayın.")),
    ),

    // ---------- Invented sample places ----------
    Seed(
        0,
        PlaceInput(
            name = "Portakal Kahve (örnek)", category = "CAFE",
            description = "Kaleiçi'nin dar sokaklarında avlulu bir kahveci. Üçüncü nesil kahve ve portakallı kek.",
            address = "Kaleiçi, Muratpaşa", hours = "09:00 - 23:00", lat = 36.8838, lng = 30.7061,
        ),
        listOf(Triple(1, 5, "Portakallı kek efsane."), Triple(2, 4, "Avlusu çok sakin.")),
    ),
    Seed(
        2,
        PlaceInput(
            name = "Falez Kafe (örnek)", category = "CAFE",
            description = "Falezlerin üzerinde deniz manzaralı kafe. Kahvaltı gün boyu servis ediliyor.",
            address = "Metin Kasapoğlu Cad., Muratpaşa", hours = "08:00 - 00:00", lat = 36.8690, lng = 30.7240,
        ),
        listOf(Triple(0, 4, "Manzarası güzel, fiyatlar ortalama.")),
    ),
    Seed(
        1,
        PlaceInput(
            name = "Sessiz Masa Çalışma Alanı (örnek)", category = "STUDY",
            description = "Hızlı internet, bol priz ve sessiz bölümler. Öğrencilere indirimli.",
            address = "Işıklar Cad., Muratpaşa", hours = "08:00 - 22:00", lat = 36.8822, lng = 30.7103,
        ),
        listOf(Triple(0, 5, "Final haftasında kurtarıcı."), Triple(2, 3, "Akşam yer bulmak zor.")),
    ),
    Seed(
        0,
        PlaceInput(
            name = "Kampüs Kütüphane Kafe (örnek)", category = "STUDY",
            description = "Üniversiteye yakın, grup çalışmasına uygun büyük masaları olan çalışma alanı.",
            address = "Dumlupınar Bulvarı, Konyaaltı", hours = "7/24 açık", lat = 36.8955, lng = 30.6580,
        ),
        listOf(Triple(1, 4, "Gece de açık olması büyük artı.")),
    ),
    Seed(
        2,
        PlaceInput(
            name = "Liman Sofrası (örnek)", category = "RESTAURANT",
            description = "Eski liman manzaralı balık ve meze restoranı.",
            address = "Yat Limanı, Kaleiçi, Muratpaşa", hours = "12:00 - 00:00", lat = 36.8845, lng = 30.7030,
        ),
        listOf(Triple(0, 4, "Mezeler taze."), Triple(1, 5, "Rezervasyon yaptırın.")),
    ),

    // ---------- Invented sample events ----------
    Seed(
        1,
        PlaceInput(
            name = "Akdeniz Akustik Gecesi (örnek)", category = "CONCERT",
            description = "Yerel grupların sahne aldığı akustik konser. Giriş ücretsiz.",
            address = "Karaalioğlu Parkı, Muratpaşa", hours = "Kapı açılışı 19:00", eventDate = inDays(9, "20:00"),
            lat = 36.8790, lng = 30.7056,
        ),
        listOf(Triple(0, 5, "Geçen yıl çok keyifliydi.")),
    ),
    Seed(
        2,
        PlaceInput(
            name = "Şehir Senfoni Konseri (örnek)", category = "CONCERT",
            description = "Klasik müzik ve film müziklerinden oluşan özel program.",
            address = "Atatürk Kültür Merkezi, Muratpaşa", hours = "Kapı açılışı 19:30", eventDate = inDays(14, "20:30"),
            lat = 36.8895, lng = 30.6745,
        ),
        emptyList(),
    ),
    Seed(
        0,
        PlaceInput(
            name = "Antalya Fotoğrafları Sergisi (örnek)", category = "EXHIBITION",
            description = "Şehrin 1950'lerden bugüne değişimini anlatan fotoğraf sergisi.",
            address = "Kaleiçi, Muratpaşa", hours = "10:00 - 18:00", eventDate = inDays(5, "10:00"),
            lat = 36.8860, lng = 30.7022,
        ),
        listOf(Triple(1, 4, "Eski liman fotoğrafları çok etkileyici.")),
    ),
    Seed(
        1,
        PlaceInput(
            name = "Genç Sanatçılar Sergisi (örnek)", category = "EXHIBITION",
            description = "Üniversite öğrencilerinin resim ve heykel çalışmaları.",
            address = "Konyaaltı, Antalya", hours = "11:00 - 19:00", eventDate = inDays(12, "11:00"),
            lat = 36.8850, lng = 30.6620,
        ),
        emptyList(),
    ),
)
