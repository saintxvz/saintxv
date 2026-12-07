package com.walletz.app.data

import com.walletz.app.data.entity.PocketEntity

object CategoryCatalog {
    const val TYPE_INCOME = "INCOME"
    const val TYPE_EXPENSE = "EXPENSE"
    const val TYPE_TRANSFER = "TRANSFER"

    const val CATEGORY_ADJUSTMENT = "Adjustment"
    const val CATEGORY_TRANSFER = "Transfer"

    const val WALLET_TUNAI = "Cash"
    const val WALLET_SHOPEEPAY = "ShopeePay"
    const val WALLET_OVO = "OVO"

    const val ICON_CASH = "cash"
    const val ICON_SHOPEEPAY = "shopeepay"
    const val ICON_OVO = "ovo"
    const val ICON_BANK = "bank"
    const val ICON_CARD = "card"
    const val ICON_SAVINGS = "savings"

    data class PocketPreset(
        val name: String,
        val iconKey: String,
        val colorHex: String
    )

    val DEFAULT_POCKET_PRESETS = listOf(
        PocketPreset(WALLET_TUNAI, ICON_CASH, "#D8C9A3"),
        PocketPreset(WALLET_SHOPEEPAY, ICON_SHOPEEPAY, "#FFA94D"),
        PocketPreset(WALLET_OVO, ICON_OVO, "#A78BFA")
    )

    val EXTRA_POCKET_PRESETS = listOf(
        PocketPreset("GoPay", ICON_CARD, "#5FD3A0"),
        PocketPreset("DANA", ICON_CARD, "#60A5FA"),
        PocketPreset("BCA", ICON_BANK, "#60A5FA"),
        PocketPreset("BRI", ICON_BANK, "#93C5FD"),
        PocketPreset("Mandiri", ICON_BANK, "#FBBF24"),
        PocketPreset("SeaBank", ICON_BANK, "#FB923C"),
        PocketPreset("Savings", ICON_SAVINGS, "#5FD3A0"),
        PocketPreset("Emergency", ICON_SAVINGS, "#F472B6")
    )

    val ALL_POCKET_PRESETS = DEFAULT_POCKET_PRESETS + EXTRA_POCKET_PRESETS

    val POCKET_ICON_KEYS = listOf(
        ICON_CASH,
        ICON_SHOPEEPAY,
        ICON_OVO,
        ICON_BANK,
        ICON_CARD,
        ICON_SAVINGS
    )

    val POCKET_COLOR_HEXES = listOf(
        "#D8C9A3",
        "#FFA94D",
        "#A78BFA",
        "#5FD3A0",
        "#60A5FA",
        "#F472B6",
        "#E5E5E5"
    )

    val WALLET_SOURCES = listOf(
        WALLET_TUNAI,
        WALLET_SHOPEEPAY,
        WALLET_OVO
    )

    /** True jika [name] adalah pocket Cash/Tunai (termasuk alias "tunai"/"cash"). Pocket ini terkunci. */
    fun isCashPocketName(name: String?): Boolean =
        name != null && normalizeWalletSource(name).equals(WALLET_TUNAI, ignoreCase = true) && name.isNotBlank()

    fun isCashPocket(pocket: PocketEntity): Boolean = isCashPocketName(pocket.name)

    /**
     * True bila pasangan ([walletA], [walletB]) sama dengan pasangan ([first], [second]) pada urutan
     * mana pun, tanpa memperhatikan huruf besar/kecil. Nama dinormalisasi lebih dulu.
     */
    fun isWalletPair(walletA: String?, walletB: String?, first: String, second: String): Boolean {
        val a = normalizeWalletSource(walletA)
        val b = normalizeWalletSource(walletB)
        return (a.equals(first, ignoreCase = true) && b.equals(second, ignoreCase = true)) ||
            (a.equals(second, ignoreCase = true) && b.equals(first, ignoreCase = true))
    }

    fun defaultPocketEntities(): List<PocketEntity> =
        DEFAULT_POCKET_PRESETS.mapIndexed { idx, preset ->
            PocketEntity(
                id = 0L,
                name = preset.name,
                sortOrder = idx,
                iconKey = preset.iconKey,
                colorHex = preset.colorHex
            )
        }

    fun inferPresetForName(rawName: String): PocketPreset {
        val trimmed = rawName.trim()
        val matched = ALL_POCKET_PRESETS.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        if (matched != null) return matched
        // Cocokkan per kata (token), bukan substring: "bridge" bukan BRI, "blue" bukan Blu.
        val tokens = trimmed.lowercase().split(NON_WORD_REGEX).filter { it.isNotEmpty() }
        fun hasWord(vararg words: String) = tokens.any { it in words }
        fun hasPrefix(vararg prefixes: String) = tokens.any { t -> prefixes.any { t.startsWith(it) } }
        return when {
            hasPrefix("shopee") -> PocketPreset(trimmed, ICON_SHOPEEPAY, "#FFA94D")
            hasWord("ovo") && tokens.size == 1 -> PocketPreset(trimmed, ICON_OVO, "#A78BFA")
            hasWord("bca", "bri", "bni", "mandiri", "bank", "jago", "blu") ->
                PocketPreset(trimmed, ICON_BANK, "#60A5FA")
            hasPrefix("tabung", "darurat", "simpan", "saving", "emergenc", "invest") ->
                PocketPreset(trimmed, ICON_SAVINGS, "#5FD3A0")
            hasWord("gopay", "dana", "linkaja", "qris", "kartu", "card", "cards") ->
                PocketPreset(trimmed, ICON_CARD, "#5FD3A0")
            else -> PocketPreset(trimmed.ifEmpty { WALLET_TUNAI }, ICON_CASH, "#D8C9A3")
        }
    }

    private val NON_WORD_REGEX = Regex("[^\\p{L}\\p{N}]+")

    val EXPENSE_CATEGORIES = listOf(
        "Food & Drinks",
        "Transportation",
        "Bills & Installments",
        "E-Wallet Top-Up",
        "Study & Tasks",
        "Rent & Bills",
        "Shopping & Lifestyle",
        "Subscriptions",
        "Social & Dates",
        "Leisure & Hobbies",
        "Health",
        "Other"
    )

    val INCOME_CATEGORIES = listOf(
        "Allowance",
        "Salary / Freelance",
        "Side Hustle",
        "Investments",
        "Scholarship",
        "Gift / Bonus",
        "Other"
    )

    val NEED_CATEGORIES = EXPENSE_CATEGORIES

    val ALL_FILTER_CATEGORIES = (
        EXPENSE_CATEGORIES +
            INCOME_CATEGORIES +
            listOf(CATEGORY_ADJUSTMENT, CATEGORY_TRANSFER)
        ).distinct()

    fun categoriesForType(type: String): List<String> {
        return when (type) {
            TYPE_INCOME -> INCOME_CATEGORIES
            TYPE_TRANSFER -> listOf(CATEGORY_TRANSFER)
            else -> EXPENSE_CATEGORIES
        }
    }

    private val LEGACY_CATEGORY_MAP: Map<String, String> = mapOf(
        "makan & minum" to "Food & Drinks",
        "transportasi" to "Transportation",
        "kuliah & tugas" to "Study & Tasks",
        "kos & tagihan" to "Rent & Bills",
        "tagihan & cicilan" to "Bills & Installments",
        "tagihan/cicilan" to "Bills & Installments",
        "top-up e-wallet" to "E-Wallet Top-Up",
        "topup e-wallet" to "E-Wallet Top-Up",
        "hiburan & hobi" to "Leisure & Hobbies",
        "kesehatan" to "Health",
        "uang saku" to "Allowance",
        "gaji / freelance" to "Salary / Freelance",
        "beasiswa" to "Scholarship",
        "hadiah / bonus" to "Gift / Bonus",
        "belanja & gaya hidup" to "Shopping & Lifestyle",
        "langganan" to "Subscriptions",
        "nongkrong & sosial" to "Social & Dates",
        "investasi & dividen" to "Investments",
        "usaha & jualan" to "Side Hustle",
        "lainnya" to "Other",
        "penyesuaian" to CATEGORY_ADJUSTMENT,
        "transfer" to CATEGORY_TRANSFER
    )

    fun normalizeCategory(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return "Other"
        return LEGACY_CATEGORY_MAP[trimmed.lowercase()] ?: trimmed
    }

    const val MAX_POCKET_NAME_LENGTH = 24

    /**
     * Potong ke maksimal [maxChars] char UTF-16 tanpa memecah surrogate pair: bila batas jatuh tepat di
     * antara high dan low surrogate (mis. emoji), mundur satu char supaya tidak tersisa karakter tidak valid.
     */
    fun takeSafe(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        var end = maxChars.coerceAtLeast(0)
        if (end > 0 && Character.isHighSurrogate(text[end - 1]) && Character.isLowSurrogate(text[end])) {
            end -= 1
        }
        return text.substring(0, end)
    }

    fun canonicalPocketName(raw: String?): String {
        val trimmed = takeSafe(raw?.trim().orEmpty(), MAX_POCKET_NAME_LENGTH).trim()
        if (trimmed.isEmpty()) return ""
        return normalizeWalletSource(trimmed)
    }


    fun normalizeLegacyAdjustmentTitle(rawTitle: String, normalizedCategory: String): String {
        val trimmed = rawTitle.trim()
        if (normalizedCategory != CATEGORY_ADJUSTMENT || trimmed.isEmpty()) return trimmed
        var result = if (trimmed.startsWith("Penyesuaian Saldo", ignoreCase = true)) {
            "Balance Adjustment" + trimmed.substring("Penyesuaian Saldo".length)
        } else {
            trimmed
        }
        val legacySuffixes = listOf(
            "(Tunai)" to "($WALLET_TUNAI)",
            "(Tabungan)" to "(Savings)",
            "(Darurat)" to "(Emergency)"
        )
        for ((oldSuffix, newSuffix) in legacySuffixes) {
            if (result.endsWith(oldSuffix, ignoreCase = true)) {
                result = result.dropLast(oldSuffix.length) + newSuffix
                break
            }
        }
        return result
    }

    /**
     * Ganti akhiran " (oldName)" pada judul penyesuaian dengan " (newName)". Null bila judul tidak
     * berakhiran itu. Dipakai rename dan hapus pocket supaya judul tidak memuat pocket yang sudah hilang.
     */
    fun renameAdjustmentTitleSuffix(title: String, oldName: String, newName: String): String? {
        val oldSuffix = " ($oldName)"
        if (!title.endsWith(oldSuffix, ignoreCase = true)) return null
        return title.dropLast(oldSuffix.length) + " ($newName)"
    }

    private val BOILERPLATE_NOTES = listOf(
        "Manual balance adjustment", "Penyesuaian saldo manual",
        "From needs list", "Dari daftar kebutuhan",
        "Automatic recurring transaction", "Transaksi rutin otomatis"
    )

    /**
     * True bila [note] adalah catatan standar dalam bahasa Inggris ATAU Indonesia. Catatan standar
     * disimpan sesuai bahasa saat dibuat (dan impor menormalkan ke Inggris), jadi pencocokan harus
     * mencakup kedua bahasa agar tidak tampil sebagai catatan kustom setelah ganti bahasa.
     */
    fun isBoilerplateNote(note: String): Boolean {
        val trimmed = note.trim()
        return BOILERPLATE_NOTES.any { it.equals(trimmed, ignoreCase = true) }
    }

    private const val ADJUST_TITLE_EN = "Balance Adjustment"
    private const val ADJUST_TITLE_ID = "Penyesuaian Saldo"

    /** Terjemahkan awalan judul penyesuaian standar ke bahasa tampilan; judul kustom tidak diubah. */
    fun displayAdjustmentTitle(title: String, isIndonesian: Boolean): String {
        val (from, to) = if (isIndonesian) ADJUST_TITLE_EN to ADJUST_TITLE_ID else ADJUST_TITLE_ID to ADJUST_TITLE_EN
        return if (title.startsWith(from, ignoreCase = true)) to + title.substring(from.length) else title
    }

    fun normalizeLegacyBoilerplateNote(rawNote: String): String {
        return when (rawNote.trim().lowercase()) {
            "penyesuaian saldo manual" -> "Manual balance adjustment"
            "dari daftar kebutuhan" -> "From needs list"
            "transaksi rutin otomatis" -> "Automatic recurring transaction"
            else -> rawNote
        }
    }

    fun normalizeWalletSource(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return WALLET_TUNAI
        return when (trimmed.lowercase()) {
            "tunai", "cash" -> WALLET_TUNAI
            "shopeepay", "shopee pay" -> WALLET_SHOPEEPAY
            "ovo" -> WALLET_OVO
            "gopay", "go pay" -> "GoPay"
            "dana" -> "DANA"
            "bca" -> "BCA"
            "bri" -> "BRI"
            "mandiri" -> "Mandiri"
            "seabank", "sea bank" -> "SeaBank"
            "tabungan", "savings" -> "Savings"
            "darurat", "emergency" -> "Emergency"
            else -> trimmed
        }
    }

    fun displayCategory(raw: String?, isIndonesian: Boolean): String {
        val norm = normalizeCategory(raw)
        if (!isIndonesian) return norm
        return when (norm) {
            "Food & Drinks" -> "Makan & Minum"
            "Transportation" -> "Transportasi"
            "Study & Tasks" -> "Kuliah & Tugas"
            "Bills & Installments" -> "Tagihan & Cicilan"
            "E-Wallet Top-Up" -> "Top-up E-Wallet"
            "Rent & Bills" -> "Kos & Tagihan"
            "Leisure & Hobbies" -> "Hiburan & Hobi"
            "Health" -> "Kesehatan"
            "Allowance" -> "Uang Saku"
            "Salary / Freelance" -> "Gaji / Freelance"
            "Scholarship" -> "Beasiswa"
                        "Gift / Bonus" -> "Hadiah / Bonus"
            "Shopping & Lifestyle" -> "Belanja & Gaya Hidup"
            "Subscriptions" -> "Langganan"
            "Social & Dates" -> "Nongkrong & Sosial"
            "Investments" -> "Investasi & Dividen"
            "Side Hustle" -> "Usaha & Jualan"
            "Other" -> "Lainnya"
            CATEGORY_ADJUSTMENT -> "Penyesuaian"
            CATEGORY_TRANSFER -> "Transfer"
            else -> norm
        }
    }

    /** Label ringkas untuk chip kategori supaya nama panjang tidak terpotong (T6). */
    fun displayCategoryShort(raw: String?, isIndonesian: Boolean): String {
        val norm = normalizeCategory(raw)
        return if (!isIndonesian) {
            when (norm) {
                "Food & Drinks" -> "Food"
                "Transportation" -> "Transport"
                "Study & Tasks" -> "Study"
                "Bills & Installments" -> "Bills"
                "E-Wallet Top-Up" -> "Top-Up"
                "Rent & Bills" -> "Rent"
                "Leisure & Hobbies" -> "Leisure"
                "Salary / Freelance" -> "Salary"
                                "Gift / Bonus" -> "Bonus"
                "Shopping & Lifestyle" -> "Shopping"
                "Subscriptions" -> "Subs"
                "Social & Dates" -> "Social"
                "Investments" -> "Invest"
                "Side Hustle" -> "Hustle"
                else -> norm
            }
        } else {
            when (norm) {
                "Food & Drinks" -> "Makan"
                "Transportation" -> "Transport"
                "Study & Tasks" -> "Kuliah"
                "Bills & Installments" -> "Tagihan"
                "E-Wallet Top-Up" -> "Top-Up"
                "Rent & Bills" -> "Kos"
                "Leisure & Hobbies" -> "Hiburan"
                "Health" -> "Kesehatan"
                "Allowance" -> "Uang Saku"
                "Salary / Freelance" -> "Gaji"
                "Scholarship" -> "Beasiswa"
                                "Gift / Bonus" -> "Hadiah"
                "Shopping & Lifestyle" -> "Belanja"
                "Subscriptions" -> "Langganan"
                "Social & Dates" -> "Sosial"
                "Investments" -> "Investasi"
                "Side Hustle" -> "Usaha"
                "Other" -> "Lainnya"
                CATEGORY_ADJUSTMENT -> "Penyesuaian"
                CATEGORY_TRANSFER -> "Transfer"
                else -> norm
            }
        }
    }

    fun displayPocketName(raw: String?, isIndonesian: Boolean): String {
        val norm = normalizeWalletSource(raw)
        if (!isIndonesian) return norm
        return when (norm.lowercase()) {
            "cash", "tunai" -> "Tunai"
            "savings", "tabungan" -> "Tabungan"
            "emergency", "darurat" -> "Darurat"
            else -> norm
        }
    }

    private val EXPENSE_KEYWORD_MAP: List<Pair<List<String>, String>> = listOf(
        listOf("shopeepay", "gopay", "ovo", "dana", "linkaja", "topup", "top up", "top-up", "isi saldo", "e-wallet", "ewallet", "seabank", "jago") to "E-Wallet Top-Up",
        listOf("paylater", "spaylater", "gopaylater", "kredivo", "akulaku", "cicilan", "tagihan", "angsuran", "kredit", "listrik", "pln", "pdam", "wifi", "internet", "pulsa", "kuota", "paket data", "mobile data", "data plan", "bpjs", "pajak", "tax", "bill", "installment", "subscription", "telkomsel", "indosat", "xl", "tri", "by.u") to "Bills & Installments",
        listOf("bensin", "bbm", "pertalite", "pertamax", "solar", "fuel", "gasoline", "gojek", "grab", "maxim", "ojek", "taksi", "taxi", "parkir", "parking", "tol", "toll", "kereta", "train", "krl", "mrt", "lrt", "bus", "transjakarta", "grabcar", "goride", "uber", "commute", "transport") to "Transportation",
        listOf("kopi", "coffee", "makan", "minum", "nasi", "ayam", "mie", "bakso", "sate", "soto", "sarapan", "lunch", "dinner", "breakfast", "snack", "jajan", "roti", "teh", "tea", "boba", "warteg", "kafe", "cafe", "resto", "restaurant", "drink", "food", "meal") to "Food & Drinks",
        listOf("obat", "medicine", "dokter", "doctor", "klinik", "clinic", "apotek", "pharmacy", "vitamin", "rumah sakit", "hospital", "puskesmas", "medical", "checkup", "gigi", "dentist", "health") to "Health",
        listOf("buku", "book", "kuliah", "tugas", "kampus", "campus", "sekolah", "school", "print", "fotokopi", "atk", "stationery", "kursus", "course", "seminar", "ujian", "exam", "tuition", "study") to "Study & Tasks",
        listOf("kos", "kost", "kontrakan", "sewa", "rent", "laundry", "sabun", "deterjen", "galon", "gas", "utilities") to "Rent & Bills",
                listOf("spotify", "netflix", "icloud", "youtube premium", "chatgpt", "claude", "gemini", "gym", "fitness", "langganan", "subscription", "membership") to "Subscriptions",
        listOf("shopee", "tokopedia", "lazada", "baju", "sepatu", "skincare", "parfum", "outfit", "shopping", "belanja", "uniqlo", "zara") to "Shopping & Lifestyle",
        listOf("nongkrong", "traktir", "kondangan", "kado", "pacar", "date", "hangout", "bukber", "reuni", "sosial") to "Social & Dates",
        listOf("nonton", "bioskop", "cinema", "movie", "game", "steam", "hobi", "hobby", "konser", "concert", "liburan", "vacation", "travel") to "Leisure & Hobbies"
    )

    private val INCOME_KEYWORD_MAP: List<Pair<List<String>, String>> = listOf(
        listOf("gaji", "salary", "freelance", "proyek", "project", "honor", "upah", "fee") to "Salary / Freelance",
        listOf("uang saku", "jajan", "allowance", "kiriman", "ortu") to "Allowance",
        listOf("beasiswa", "scholarship", "kip", "lpdp") to "Scholarship",
                listOf("dividen", "dividend", "saham", "reksadana", "bibit", "ajaib", "deposito", "bunga", "invest", "crypto", "profit") to "Investments",
        listOf("jualan", "olshop", "affiliate", "afiliasi", "komisi", "commission", "side hustle", "part time", "part-time", "dagang") to "Side Hustle",
        listOf("hadiah", "bonus", "thr", "cashback", "gift", "reward", "angpao") to "Gift / Bonus"
    )

    fun suggestCategoryForTitle(title: String, type: String): String? {
        val q = title.trim().lowercase()
        if (q.length < 2) return null
        val rules = if (type == TYPE_INCOME) INCOME_KEYWORD_MAP else EXPENSE_KEYWORD_MAP
        for ((keywords, category) in rules) {
            if (keywords.any { kw -> q.contains(kw) }) return category
        }
        return null
    }
}
