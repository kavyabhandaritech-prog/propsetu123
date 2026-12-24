package com.example.ui.station

import com.example.data.model.FurnishingStatus

/** Every word on the station screens, in English and Hindi. */
internal class StationWords(private val hi: Boolean) {
    private fun w(en: String, hindi: String) = if (hi) hindi else en

    val isHindi get() = hi
    val ask get() = w("Which station?", "कौन सा स्टेशन?")
    val search get() = w("Station or area", "स्टेशन या इलाका")
    val otherLanguage get() = w("हिन्दी", "English")
    val find get() = w("Find", "खोजें")
    val saved get() = w("Saved", "सेव किए")
    val account get() = w("Account", "खाता")
    val save get() = w("Save", "सेव करें")
    val back get() = w("Back", "वापस")
    val close get() = w("Close", "बंद करें")
    val areas get() = w("Other areas", "दूसरे इलाके")
    val near get() = w("Nearest first", "सबसे पास पहले")
    val cheap get() = w("Lowest rent first", "कम किराया पहले")
    val filter get() = w("Budget and type", "बजट और प्रकार")
    val upTo get() = w("Rent up to", "किराया, अधिकतम")
    val anyRent get() = w("Any rent", "कोई भी")
    val whoFor get() = w("Who is it for?", "किसके लिए?")
    val whatKind get() = w("What kind?", "क्या चाहिए?")
    val startAgain get() = w("Start again", "फिर से शुरू करें")
    val askRent get() = w("Ask for rent", "किराया पूछें")
    val aMonth get() = w("a month", "हर महीने")
    val area get() = w("Area", "इलाका")
    val deposit get() = w("Deposit", "डिपॉज़िट")
    val toMoveIn get() = w("To move in", "शुरू में कुल")
    val sharing get() = w("Sharing", "शेयरिंग")
    val furniture get() = w("Furniture", "फर्नीचर")
    val carpetArea get() = w("Carpet area", "कार्पेट एरिया")
    val freeFrom get() = w("Free from", "कब से खाली")
    val brokerage get() = w("Brokerage", "ब्रोकरेज")
    val notStated get() = w("Not stated", "नहीं बताया")
    val noPhotos get() = w("No photos yet. Ask for them first.", "अभी फोटो नहीं हैं। पहले फोटो मांगें।")
    val tip get() = w("Visit the home before you pay anyone.", "घर देखने से पहले किसी को पैसे न दें।")
    val share get() = w("Share", "भेजें")
    val whatsApp get() = w("Ask on WhatsApp", "WhatsApp पर पूछें")
    val noWhatsApp get() = w("WhatsApp did not open. Please check that it is installed.", "WhatsApp नहीं खुला। देखें कि वह फोन में है।")
    val soonTitle get() = w("Homes are coming soon", "घर जल्द आ रहे हैं")
    val soonText get() = w("We check every home before it appears here. Please look again in a few days.", "हर घर यहां दिखाने से पहले जांचा जाता है। कुछ दिन बाद फिर देखें।")
    val nothingTitle get() = w("Nothing found", "कुछ नहीं मिला")
    val nothingText get() = w("Try another station or area, or choose All.", "दूसरा स्टेशन या इलाका लिखें, या सभी चुनें।")
    val showAll get() = w("Show everything", "सब दिखाएं")
    val noMatchTitle get() = w("No homes match", "कोई घर नहीं मिला")
    val noMatchText get() = w("Try a higher rent or another type.", "ज़्यादा किराया या दूसरा प्रकार चुनें।")
    val errorTitle get() = w("Homes could not load", "घर नहीं दिख पाए")
    val errorText get() = w("Check your internet and try again.", "इंटरनेट देखें और फिर कोशिश करें।")
    val retry get() = w("Try again", "फिर कोशिश करें")
    val goneTitle get() = w("This home is not available", "यह घर उपलब्ध नहीं है")
    val goneText get() = w("It may already be taken.", "शायद यह किसी ने ले लिया है।")
    val noSavedTitle get() = w("Nothing saved yet", "अभी कुछ सेव नहीं है")
    val noSavedText get() = w("Open a home and tap Save to keep it here.", "घर खोलें और सेव करें दबाएं।")
    val seeAll get() = w("Find homes", "घर खोजें")
    val loading get() = w("Loading homes", "घर आ रहे हैं")

    fun homes(n: Int) = if (hi) "$n घर" else if (n == 1) "1 home" else "$n homes"
    fun from(rent: Long) = if (hi) "${StationHomes.rupees(rent)} से" else "from ${StationHomes.rupees(rent)}"
    fun show(n: Int) = when {
        n == 0 -> noMatchTitle
        hi -> "$n घर देखें"
        else -> "Show " + homes(n)
    }
    fun people(n: Int) = w("$n people", "$n लोग")
    fun sqFt(n: Int) = StationHomes.indian(n.toLong()) + w(" sq ft", " वर्ग फुट")
    fun yesNo(yes: Boolean) = if (yes) w("Yes", "है") else w("None", "नहीं")
    fun name(p: Place) = if (hi) p.hindi else p.name
    fun otherName(p: Place) = if (hi) p.name else p.hindi

    fun kindTab(k: HomeKind?) = when (k) {
        null -> w("All", "सभी")
        HomeKind.FLAT -> w("Flats", "फ्लैट")
        HomeKind.ROOM -> w("Rooms", "कमरे")
        HomeKind.SHARING -> w("Sharing", "शेयरिंग")
        HomeKind.PG -> w("PG", "पीजी")
    }

    fun who(k: HomeFor?) = when (k) {
        null -> w("Anyone", "कोई भी")
        HomeFor.WOMEN -> w("Women", "महिलाएं")
        HomeFor.MEN -> w("Men", "पुरुष")
    }

    fun per(p: RentPer?): String? = when (p) {
        RentPer.PERSON -> w("per person", "प्रति व्यक्ति")
        RentPer.ROOM -> w("whole room", "पूरा कमरा")
        RentPer.FLAT -> w("whole flat", "पूरा फ्लैट")
        RentPer.TOTAL -> w("total for the flat", "पूरे फ्लैट का कुल")
        null -> null
    }

    fun furnishing(f: FurnishingStatus): String = when (f) {
        FurnishingStatus.FULLY_FURNISHED -> w("Furnished", "फर्निश्ड")
        FurnishingStatus.SEMI_FURNISHED -> w("Semi-furnished", "सेमी-फर्निश्ड")
        FurnishingStatus.UNFURNISHED, FurnishingStatus.BARE_SHELL -> w("Unfurnished", "बिना फर्नीचर")
        FurnishingStatus.NOT_STATED -> notStated
    }

    /** One plain sentence, such as "Shared room for women in a 2 BHK". */
    fun what(h: StationHome): String {
        val kind = when (h.kind) {
            HomeKind.FLAT -> h.size ?: w("Flat", "फ्लैट")
            HomeKind.ROOM -> w("Single room", "सिंगल रूम")
            HomeKind.SHARING -> w("Shared room", "शेयर रूम")
            HomeKind.PG -> w("PG", "पीजी")
        }
        val forWho = when (h.who) {
            HomeFor.WOMEN -> w("for women", "महिलाओं के लिए")
            HomeFor.MEN -> w("for men", "पुरुषों के लिए")
            null -> null
        }
        val size = if (h.kind == HomeKind.FLAT) null else h.size
        return if (hi) listOfNotNull(forWho, kind, size?.let { "($it)" }).joinToString(" ")
        else listOfNotNull(kind, forWho, size?.let { "in a $it" }).joinToString(" ")
    }

    fun distance(d: StationDistance): String = when {
        d.minutes != null -> w("${d.minutes} min walk", "${d.minutes} मिनट पैदल")
        d.metres >= 1000 -> {
            val tenths = (d.metres + 50) / 100
            if (tenths % 10 == 0) "${tenths / 10} km" else "${tenths / 10}.${tenths % 10} km"
        }
        else -> "${d.metres} m"
    }

    fun date(iso: String): String {
        val (y, m, d) = iso.split("-")
        val en = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        val hindi = listOf("जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर")
        val month = (if (hi) hindi else en).getOrNull(m.toInt() - 1) ?: return iso
        return "${d.toInt()} $month $y"
    }

    fun line(h: StationHome): String =
        what(h) + ", " + h.locality.ifBlank { name(h.place) } + (if (h.rent > 0) ", " + StationHomes.rupees(h.rent) else "")

    fun enquiry(h: StationHome): String =
        w("Hello, is this home still free?", "नमस्ते, क्या यह घर अभी खाली है?") + "\n" +
            (if (h.code.isBlank()) "" else h.code + ": ") + line(h).replace('\u00A0', ' ')
}
