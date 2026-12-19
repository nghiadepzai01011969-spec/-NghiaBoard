package com.nghiaboard.ime

enum class KeyboardLayoutType {
    VI_TELEX,
    VI_VNI_PC,
    ABCD,
    QWERTY,
    AZERTY,
    QWERTZ,
    CYRILLIC,
    ARABIC,
    GREEK,
    KOREAN,
    JAPANESE,
    THAI,
    HINDI,
    HEBREW
}

data class LanguageSpec(
    val id: String,
    val code: String,
    val localeTag: String,
    val displayName: String,
    val shortLabel: String,
    val layout: KeyboardLayoutType
)

object LanguageCatalog {

    val allLanguages: List<LanguageSpec> = listOf(
        // Featured Vietnamese & Special layouts
        LanguageSpec("vi_telex", "vi", "vi-VN", "Tiếng Việt (Telex)", "VI", KeyboardLayoutType.VI_TELEX),
        LanguageSpec("vi_vni_pc", "vi", "vi-VN", "Tiếng Việt (Việt Nam PC / VNI)", "VN-PC", KeyboardLayoutType.VI_VNI_PC),
        LanguageSpec("abcd_vn", "vi", "vi-VN", "Bàn phím ABCD (Tiếng Việt)", "ABCD", KeyboardLayoutType.ABCD),
        LanguageSpec("en_us", "en", "en-US", "Tiếng Anh (Mỹ - QWERTY)", "EN", KeyboardLayoutType.QWERTY),
        LanguageSpec("en_gb", "en", "en-GB", "Tiếng Anh (Anh)", "EN-UK", KeyboardLayoutType.QWERTY),
        LanguageSpec("en_au", "en", "en-AU", "Tiếng Anh (Úc)", "EN-AU", KeyboardLayoutType.QWERTY),
        LanguageSpec("en_ca", "en", "en-CA", "Tiếng Anh (Canada)", "EN-CA", KeyboardLayoutType.QWERTY),
        LanguageSpec("en_in", "en", "en-IN", "Tiếng Anh (Ấn Độ)", "EN-IN", KeyboardLayoutType.QWERTY),
        LanguageSpec("en_abcd", "en", "en-US", "English (ABCD Alphabetical)", "ABC", KeyboardLayoutType.ABCD),
        LanguageSpec("fr_fr", "fr", "fr-FR", "Tiếng Pháp (AZERTY)", "FR", KeyboardLayoutType.AZERTY),
        LanguageSpec("fr_ca", "fr", "fr-CA", "Tiếng Pháp (Canada)", "FR-CA", KeyboardLayoutType.QWERTY),
        LanguageSpec("fr_be", "fr", "fr-BE", "Tiếng Pháp (Bỉ - AZERTY)", "FR-BE", KeyboardLayoutType.AZERTY),
        LanguageSpec("fr_ch", "fr", "fr-CH", "Tiếng Pháp (Thụy Sĩ)", "FR-CH", KeyboardLayoutType.QWERTZ),
        LanguageSpec("de_de", "de", "de-DE", "Tiếng Đức (QWERTZ)", "DE", KeyboardLayoutType.QWERTZ),
        LanguageSpec("de_at", "de", "de-AT", "Tiếng Đức (Áo - QWERTZ)", "DE-AT", KeyboardLayoutType.QWERTZ),
        LanguageSpec("de_ch", "de", "de-CH", "Tiếng Đức (Thụy Sĩ)", "DE-CH", KeyboardLayoutType.QWERTZ),
        LanguageSpec("ru_ru", "ru", "ru-RU", "Tiếng Nga (Русский)", "RU", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("uk_ua", "uk", "uk-UA", "Tiếng Ukraina (Українська)", "UK", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("bg_bg", "bg", "bg-BG", "Tiếng Bulgaria (Български)", "BG", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("be_by", "be", "be-BY", "Tiếng Belarus (Беларуская)", "BE", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("sr_rs", "sr", "sr-RS", "Tiếng Serbia (Српски)", "SR", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("mk_mk", "mk", "mk-MK", "Tiếng Macedonia", "MK", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("kk_kz", "kk", "kk-KZ", "Tiếng Kazakh", "KK", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("ky_kg", "ky", "ky-KG", "Tiếng Kyrgyz", "KY", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("mn_mn", "mn", "mn-MN", "Tiếng Mông Cổ", "MN", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("tg_tj", "tg", "tg-TJ", "Tiếng Tajik", "TG", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("ko_kr", "ko", "ko-KR", "Tiếng Hàn (한국어 2-Set)", "KO", KeyboardLayoutType.KOREAN),
        LanguageSpec("ja_jp", "ja", "ja-JP", "Tiếng Nhật (日本語 Kana)", "JA", KeyboardLayoutType.JAPANESE),
        LanguageSpec("ja_romaji", "ja", "ja-JP", "Tiếng Nhật (Romaji)", "JA-R", KeyboardLayoutType.QWERTY),
        LanguageSpec("zh_cn", "zh", "zh-CN", "Tiếng Trung Giản thể (Pinyin)", "ZH", KeyboardLayoutType.QWERTY),
        LanguageSpec("zh_tw", "zh", "zh-TW", "Tiếng Trung Phồn thể (Pinyin)", "ZH-TW", KeyboardLayoutType.QWERTY),
        LanguageSpec("zh_hk", "zh", "zh-HK", "Tiếng Quảng Đông (HK)", "ZH-HK", KeyboardLayoutType.QWERTY),
        LanguageSpec("th_th", "th", "th-TH", "Tiếng Thái (ไทย)", "TH", KeyboardLayoutType.THAI),
        LanguageSpec("ar_sa", "ar", "ar-SA", "Tiếng Ả Rập (العربية)", "AR", KeyboardLayoutType.ARABIC),
        LanguageSpec("ar_eg", "ar", "ar-EG", "Tiếng Ả Rập (Ai Cập)", "AR-EG", KeyboardLayoutType.ARABIC),
        LanguageSpec("fa_ir", "fa", "fa-IR", "Tiếng Ba Tư (فارسی)", "FA", KeyboardLayoutType.ARABIC),
        LanguageSpec("ur_pk", "ur", "ur-PK", "Tiếng Urdu (اردو)", "UR", KeyboardLayoutType.ARABIC),
        LanguageSpec("ps_af", "ps", "ps-AF", "Tiếng Pashto", "PS", KeyboardLayoutType.ARABIC),
        LanguageSpec("ku_iq", "ku", "ku-IQ", "Tiếng Kurd (Sorani)", "KU", KeyboardLayoutType.ARABIC),
        LanguageSpec("ug_cn", "ug", "ug-CN", "Tiếng Duy Ngô Nhĩ", "UG", KeyboardLayoutType.ARABIC),
        LanguageSpec("el_gr", "el", "el-GR", "Tiếng Hy Lạp (Ελληνικά)", "EL", KeyboardLayoutType.GREEK),
        LanguageSpec("hi_in", "hi", "hi-IN", "Tiếng Hindi (हिन्दी)", "HI", KeyboardLayoutType.HINDI),
        LanguageSpec("mr_in", "mr", "mr-IN", "Tiếng Marathi", "MR", KeyboardLayoutType.HINDI),
        LanguageSpec("ne_np", "ne", "ne-NP", "Tiếng Nepal", "NE", KeyboardLayoutType.HINDI),
        LanguageSpec("sa_in", "sa", "sa-IN", "Tiếng Phạn (Sanskrit)", "SA", KeyboardLayoutType.HINDI),
        LanguageSpec("he_il", "he", "he-IL", "Tiếng Do Thái (עברית)", "HE", KeyboardLayoutType.HEBREW),
        LanguageSpec("es_es", "es", "es-ES", "Tiếng Tây Ban Nha (TBN)", "ES", KeyboardLayoutType.QWERTY),
        LanguageSpec("es_mx", "es", "es-MX", "Tiếng Tây Ban Nha (Mexico)", "ES-MX", KeyboardLayoutType.QWERTY),
        LanguageSpec("es_ar", "es", "es-AR", "Tiếng Tây Ban Nha (Argentina)", "ES-AR", KeyboardLayoutType.QWERTY),
        LanguageSpec("pt_br", "pt", "pt-BR", "Tiếng Bồ Đào Nha (Brazil)", "PT-BR", KeyboardLayoutType.QWERTY),
        LanguageSpec("pt_pt", "pt", "pt-PT", "Tiếng Bồ Đào Nha (BĐN)", "PT", KeyboardLayoutType.QWERTY),
        LanguageSpec("it_it", "it", "it-IT", "Tiếng Ý (Italiano)", "IT", KeyboardLayoutType.QWERTY),
        LanguageSpec("nl_nl", "nl", "nl-NL", "Tiếng Hà Lan (Nederlands)", "NL", KeyboardLayoutType.QWERTY),
        LanguageSpec("nl_be", "nl", "nl-BE", "Tiếng Hà Lan (Bỉ)", "NL-BE", KeyboardLayoutType.AZERTY),
        LanguageSpec("pl_pl", "pl", "pl-PL", "Tiếng Ba Lan (Polski)", "PL", KeyboardLayoutType.QWERTY),
        LanguageSpec("cs_cz", "cs", "cs-CZ", "Tiếng Séc (Čeština)", "CS", KeyboardLayoutType.QWERTZ),
        LanguageSpec("sk_sk", "sk", "sk-SK", "Tiếng Slovakia", "SK", KeyboardLayoutType.QWERTZ),
        LanguageSpec("hu_hu", "hu", "hu-HU", "Tiếng Hungary (Magyar)", "HU", KeyboardLayoutType.QWERTZ),
        LanguageSpec("hr_hr", "hr", "hr-HR", "Tiếng Croatia", "HR", KeyboardLayoutType.QWERTZ),
        LanguageSpec("sl_si", "sl", "sl-SI", "Tiếng Slovenia", "SL", KeyboardLayoutType.QWERTZ),
        LanguageSpec("bs_ba", "bs", "bs-BA", "Tiếng Bosnia", "BS", KeyboardLayoutType.QWERTZ),
        LanguageSpec("ro_ro", "ro", "ro-RO", "Tiếng Romania", "RO", KeyboardLayoutType.QWERTY),
        LanguageSpec("tr_tr", "tr", "tr-TR", "Tiếng Thổ Nhĩ Kỳ (Türkçe)", "TR", KeyboardLayoutType.QWERTY),
        LanguageSpec("sv_se", "sv", "sv-SE", "Tiếng Thụy Điển", "SV", KeyboardLayoutType.QWERTY),
        LanguageSpec("no_no", "nb", "nb-NO", "Tiếng Na Uy", "NO", KeyboardLayoutType.QWERTY),
        LanguageSpec("da_dk", "da", "da-DK", "Tiếng Đan Mạch", "DA", KeyboardLayoutType.QWERTY),
        LanguageSpec("fi_fi", "fi", "fi-FI", "Tiếng Phần Lan", "FI", KeyboardLayoutType.QWERTY),
        LanguageSpec("is_is", "is", "is-IS", "Tiếng Iceland", "IS", KeyboardLayoutType.QWERTY),
        LanguageSpec("id_id", "id", "id-ID", "Tiếng Indonesia", "ID", KeyboardLayoutType.QWERTY),
        LanguageSpec("ms_my", "ms", "ms-MY", "Tiếng Mã Lai (Bahasa Melayu)", "MS", KeyboardLayoutType.QWERTY),
        LanguageSpec("tl_ph", "tl", "tl-PH", "Tiếng Tagalog (Philippines)", "TL", KeyboardLayoutType.QWERTY),
        LanguageSpec("ceb_ph", "ceb", "ceb-PH", "Tiếng Cebuano", "CEB", KeyboardLayoutType.QWERTY),
        LanguageSpec("jv_id", "jv", "jv-ID", "Tiếng Java", "JV", KeyboardLayoutType.QWERTY),
        LanguageSpec("su_id", "su", "su-ID", "Tiếng Sunda", "SU", KeyboardLayoutType.QWERTY),
        LanguageSpec("km_kh", "km", "km-KH", "Tiếng Khmer (Campuchia)", "KM", KeyboardLayoutType.QWERTY),
        LanguageSpec("lo_la", "lo", "lo-LA", "Tiếng Lào", "LO", KeyboardLayoutType.QWERTY),
        LanguageSpec("my_mm", "my", "my-MM", "Tiếng Myanmar", "MY", KeyboardLayoutType.QWERTY),
        LanguageSpec("bn_bd", "bn", "bn-BD", "Tiếng Bengal", "BN", KeyboardLayoutType.QWERTY),
        LanguageSpec("ta_in", "ta", "ta-IN", "Tiếng Tamil", "TA", KeyboardLayoutType.QWERTY),
        LanguageSpec("te_in", "te", "te-IN", "Tiếng Telugu", "TE", KeyboardLayoutType.QWERTY),
        LanguageSpec("kn_in", "kn", "kn-IN", "Tiếng Kannada", "KN", KeyboardLayoutType.QWERTY),
        LanguageSpec("ml_in", "ml", "ml-IN", "Tiếng Malayalam", "ML", KeyboardLayoutType.QWERTY),
        LanguageSpec("gu_in", "gu", "gu-IN", "Tiếng Gujarati", "GU", KeyboardLayoutType.QWERTY),
        LanguageSpec("pa_in", "pa", "pa-IN", "Tiếng Punjab", "PA", KeyboardLayoutType.QWERTY),
        LanguageSpec("or_in", "or", "or-IN", "Tiếng Odia", "OR", KeyboardLayoutType.QWERTY),
        LanguageSpec("as_in", "as", "as-IN", "Tiếng Assam", "AS", KeyboardLayoutType.QWERTY),
        LanguageSpec("si_lk", "si", "si-LK", "Tiếng Sinhala", "SI", KeyboardLayoutType.QWERTY),
        LanguageSpec("ka_ge", "ka", "ka-GE", "Tiếng Gruzia (Georgia)", "KA", KeyboardLayoutType.QWERTY),
        LanguageSpec("hy_am", "hy", "hy-AM", "Tiếng Armenia", "HY", KeyboardLayoutType.QWERTY),
        LanguageSpec("az_az", "az", "az-AZ", "Tiếng Azerbaijan", "AZ", KeyboardLayoutType.QWERTY),
        LanguageSpec("uz_uz", "uz", "uz-UZ", "Tiếng Uzbek", "UZ", KeyboardLayoutType.QWERTY),
        LanguageSpec("tk_tm", "tk", "tk-TM", "Tiếng Turkmen", "TK", KeyboardLayoutType.QWERTY),
        LanguageSpec("sq_al", "sq", "sq-AL", "Tiếng Albania", "SQ", KeyboardLayoutType.QWERTY),
        LanguageSpec("et_ee", "et", "et-EE", "Tiếng Estonia", "ET", KeyboardLayoutType.QWERTY),
        LanguageSpec("lv_lv", "lv", "lv-LV", "Tiếng Latvia", "LV", KeyboardLayoutType.QWERTY),
        LanguageSpec("lt_lt", "lt", "lt-LT", "Tiếng Litva", "LT", KeyboardLayoutType.QWERTY),
        LanguageSpec("ca_es", "ca", "ca-ES", "Tiếng Catalan", "CA", KeyboardLayoutType.QWERTY),
        LanguageSpec("eu_es", "eu", "eu-ES", "Tiếng Basque", "EU", KeyboardLayoutType.QWERTY),
        LanguageSpec("gl_es", "gl", "gl-ES", "Tiếng Galicia", "GL", KeyboardLayoutType.QWERTY),
        LanguageSpec("cy_gb", "cy", "cy-GB", "Tiếng Wales", "CY", KeyboardLayoutType.QWERTY),
        LanguageSpec("ga_ie", "ga", "ga-IE", "Tiếng Ireland", "GA", KeyboardLayoutType.QWERTY),
        LanguageSpec("gd_gb", "gd", "gd-GB", "Tiếng Scotland Gaelic", "GD", KeyboardLayoutType.QWERTY),
        LanguageSpec("mt_mt", "mt", "mt-MT", "Tiếng Malta", "MT", KeyboardLayoutType.QWERTY),
        LanguageSpec("lb_lu", "lb", "lb-LU", "Tiếng Luxembourg", "LB", KeyboardLayoutType.QWERTZ),
        LanguageSpec("fy_nl", "fy", "fy-NL", "Tiếng Frisia", "FY", KeyboardLayoutType.QWERTY),
        LanguageSpec("eo_001", "eo", "eo", "Tiếng Quốc tế ngữ (Esperanto)", "EO", KeyboardLayoutType.QWERTY),
        LanguageSpec("la_va", "la", "la", "Tiếng Latin", "LA", KeyboardLayoutType.QWERTY),
        LanguageSpec("af_za", "af", "af-ZA", "Tiếng Afrikaans", "AF", KeyboardLayoutType.QWERTY),
        LanguageSpec("sw_ke", "sw", "sw-KE", "Tiếng Swahili", "SW", KeyboardLayoutType.QWERTY),
        LanguageSpec("zu_za", "zu", "zu-ZA", "Tiếng Zulu", "ZU", KeyboardLayoutType.QWERTY),
        LanguageSpec("xh_za", "xh", "xh-ZA", "Tiếng Xhosa", "XH", KeyboardLayoutType.QWERTY),
        LanguageSpec("yo_ng", "yo", "yo-NG", "Tiếng Yoruba", "YO", KeyboardLayoutType.QWERTY),
        LanguageSpec("ig_ng", "ig", "ig-NG", "Tiếng Igbo", "IG", KeyboardLayoutType.QWERTY),
        LanguageSpec("ha_ng", "ha", "ha-NG", "Tiếng Hausa", "HA", KeyboardLayoutType.QWERTY),
        LanguageSpec("am_et", "am", "am-ET", "Tiếng Amharic", "AM", KeyboardLayoutType.QWERTY),
        LanguageSpec("om_et", "om", "om-ET", "Tiếng Oromo", "OM", KeyboardLayoutType.QWERTY),
        LanguageSpec("ti_et", "ti", "ti-ET", "Tiếng Tigrinya", "TI", KeyboardLayoutType.QWERTY),
        LanguageSpec("so_so", "so", "so-SO", "Tiếng Somali", "SO", KeyboardLayoutType.QWERTY),
        LanguageSpec("mg_mg", "mg", "mg-MG", "Tiếng Malagasy", "MG", KeyboardLayoutType.QWERTY),
        LanguageSpec("rw_rw", "rw", "rw-RW", "Tiếng Kinyarwanda", "RW", KeyboardLayoutType.QWERTY),
        LanguageSpec("sn_zw", "sn", "sn-ZW", "Tiếng Shona", "SN", KeyboardLayoutType.QWERTY),
        LanguageSpec("ny_mw", "ny", "ny-MW", "Tiếng Chichewa", "NY", KeyboardLayoutType.QWERTY),
        LanguageSpec("st_za", "st", "st-ZA", "Tiếng Sesotho", "ST", KeyboardLayoutType.QWERTY),
        LanguageSpec("tn_za", "tn", "tn-ZA", "Tiếng Setswana", "TN", KeyboardLayoutType.QWERTY),
        LanguageSpec("ts_za", "ts", "ts-ZA", "Tiếng Tsonga", "TS", KeyboardLayoutType.QWERTY),
        LanguageSpec("ve_za", "ve", "ve-ZA", "Tiếng Venda", "VE", KeyboardLayoutType.QWERTY),
        LanguageSpec("ln_cd", "ln", "ln-CD", "Tiếng Lingala", "LN", KeyboardLayoutType.QWERTY),
        LanguageSpec("lg_ug", "lg", "lg-UG", "Tiếng Luganda", "LG", KeyboardLayoutType.QWERTY),
        LanguageSpec("wo_sn", "wo", "wo-SN", "Tiếng Wolof", "WO", KeyboardLayoutType.AZERTY),
        LanguageSpec("bm_ml", "bm", "bm-ML", "Tiếng Bambara", "BM", KeyboardLayoutType.AZERTY),
        LanguageSpec("ff_sn", "ff", "ff-SN", "Tiếng Fulah", "FF", KeyboardLayoutType.AZERTY),
        LanguageSpec("ak_gh", "ak", "ak-GH", "Tiếng Akan / Twi", "AK", KeyboardLayoutType.QWERTY),
        LanguageSpec("ee_gh", "ee", "ee-GH", "Tiếng Ewe", "EE", KeyboardLayoutType.QWERTY),
        LanguageSpec("mi_nz", "mi", "mi-NZ", "Tiếng Maori", "MI", KeyboardLayoutType.QWERTY),
        LanguageSpec("sm_ws", "sm", "sm-WS", "Tiếng Samoa", "SM", KeyboardLayoutType.QWERTY),
        LanguageSpec("to_to", "to", "to-TO", "Tiếng Tonga", "TO", KeyboardLayoutType.QWERTY),
        LanguageSpec("fj_fj", "fj", "fj-FJ", "Tiếng Fiji", "FJ", KeyboardLayoutType.QWERTY),
        LanguageSpec("haw_us", "haw", "haw-US", "Tiếng Hawaii", "HAW", KeyboardLayoutType.QWERTY),
        LanguageSpec("ht_ht", "ht", "ht-HT", "Tiếng Haiti Creole", "HT", KeyboardLayoutType.QWERTY),
        LanguageSpec("qu_pe", "qu", "qu-PE", "Tiếng Quechua", "QU", KeyboardLayoutType.QWERTY),
        LanguageSpec("gn_py", "gn", "gn-PY", "Tiếng Guarani", "GN", KeyboardLayoutType.QWERTY),
        LanguageSpec("ay_bo", "ay", "ay-BO", "Tiếng Aymara", "AY", KeyboardLayoutType.QWERTY),
        LanguageSpec("nah_mx", "nah", "nah-MX", "Tiếng Nahuatl", "NAH", KeyboardLayoutType.QWERTY),
        LanguageSpec("co_fr", "co", "co-FR", "Tiếng Corsica", "CO", KeyboardLayoutType.AZERTY),
        LanguageSpec("br_fr", "br", "br-FR", "Tiếng Breton", "BR", KeyboardLayoutType.AZERTY),
        LanguageSpec("oc_fr", "oc", "oc-FR", "Tiếng Occitan", "OC", KeyboardLayoutType.AZERTY),
        LanguageSpec("sc_it", "sc", "sc-IT", "Tiếng Sardinia", "SC", KeyboardLayoutType.QWERTY),
        LanguageSpec("rm_ch", "rm", "rm-CH", "Tiếng Romansh", "RM", KeyboardLayoutType.QWERTZ),
        LanguageSpec("fo_fo", "fo", "fo-FO", "Tiếng Faroe", "FO", KeyboardLayoutType.QWERTY),
        LanguageSpec("se_no", "se", "se-NO", "Tiếng Bắc Sami", "SE", KeyboardLayoutType.QWERTY),
        LanguageSpec("tt_ru", "tt", "tt-RU", "Tiếng Tatar", "TT", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("ba_ru", "ba", "ba-RU", "Tiếng Bashkir", "BA", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("cv_ru", "cv", "cv-RU", "Tiếng Chuvash", "CV", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("ce_ru", "ce", "ce-RU", "Tiếng Chechen", "CE", KeyboardLayoutType.CYRILLIC),
        LanguageSpec("yi_001", "yi", "yi", "Tiếng Yiddish", "YI", KeyboardLayoutType.HEBREW),
        LanguageSpec("sd_pk", "sd", "sd-PK", "Tiếng Sindhi", "SD", KeyboardLayoutType.ARABIC),
        LanguageSpec("bo_cn", "bo", "bo-CN", "Tiếng Tây Tạng", "BO", KeyboardLayoutType.QWERTY),
        LanguageSpec("dz_bt", "dz", "dz-BT", "Tiếng Dzongkha", "DZ", KeyboardLayoutType.QWERTY),
        LanguageSpec("dv_mv", "dv", "dv-MV", "Tiếng Dhivehi", "DV", KeyboardLayoutType.QWERTY),
        LanguageSpec("tet_tl", "tet", "tet-TL", "Tiếng Tetum", "TET", KeyboardLayoutType.QWERTY),
        LanguageSpec("tpi_pg", "tpi", "tpi-PG", "Tiếng Tok Pisin", "TPI", KeyboardLayoutType.QWERTY),
        LanguageSpec("war_ph", "war", "war-PH", "Tiếng Waray", "WAR", KeyboardLayoutType.QWERTY),
        LanguageSpec("ilo_ph", "ilo", "ilo-PH", "Tiếng Ilocano", "ILO", KeyboardLayoutType.QWERTY),
        LanguageSpec("hil_ph", "hil", "hil-PH", "Tiếng Hiligaynon", "HIL", KeyboardLayoutType.QWERTY),
        LanguageSpec("bcl_ph", "bcl", "bcl-PH", "Tiếng Bikol", "BCL", KeyboardLayoutType.QWERTY)
    )

    private val byId = allLanguages.associateBy { it.id }

    fun findById(id: String): LanguageSpec = byId[id] ?: allLanguages.first()

    fun getRowsForLayout(layout: KeyboardLayoutType): Triple<List<String>, List<String>, List<String>> {
        return when (layout) {
            KeyboardLayoutType.ABCD -> Triple(
                listOf("a", "b", "c", "d", "e", "f", "g", "h", "i", "j"),
                listOf("k", "l", "m", "n", "o", "p", "q", "r", "s"),
                listOf("t", "u", "v", "w", "x", "y", "z")
            )
            KeyboardLayoutType.AZERTY -> Triple(
                listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
                listOf("w", "x", "c", "v", "b", "n", "'")
            )
            KeyboardLayoutType.QWERTZ -> Triple(
                listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("y", "x", "c", "v", "b", "n", "m")
            )
            KeyboardLayoutType.CYRILLIC -> Triple(
                listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"),
                listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
                listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю")
            )
            KeyboardLayoutType.ARABIC -> Triple(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج"),
                listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
                listOf("ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ")
            )
            KeyboardLayoutType.GREEK -> Triple(
                listOf(";", "ς", "ε", "ρ", "τ", "υ", "θ", "ι", "ο", "π"),
                listOf("α", "σ", "δ", "φ", "γ", "η", "ξ", "κ", "λ"),
                listOf("ζ", "χ", "ψ", "ω", "β", "ν", "μ")
            )
            KeyboardLayoutType.KOREAN -> Triple(
                listOf("ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "ㅛ", "ㅕ", "ㅑ", "ㅐ", "ㅔ"),
                listOf("ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅗ", "ㅓ", "ㅏ", "ㅣ"),
                listOf("ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅠ", "ㅜ", "ㅡ")
            )
            KeyboardLayoutType.JAPANESE -> Triple(
                listOf("あ", "か", "さ", "た", "な", "は", "ま", "や", "ら", "わ"),
                listOf("い", "き", "し", "ち", "に", "ひ", "み", "り", "ん"),
                listOf("う", "く", "す", "つ", "ぬ", "ふ", "む", "る", "を")
            )
            KeyboardLayoutType.THAI -> Triple(
                listOf("ๆ", "ไ", "ำ", "พ", "ะ", "ั", "ี", "ร", "น", "ย", "บ"),
                listOf("ฟ", "ห", "ก", "ด", "เ", "้", "่", "า", "ส", "ว", "ง"),
                listOf("ผ", "ป", "แ", "อ", "ิ", "ื", "ท", "ม", "ใ", "ฝ")
            )
            KeyboardLayoutType.HINDI -> Triple(
                listOf("ौ", "ै", "ा", "ी", "ू", "ब", "ह", "ग", "द", "ज"),
                listOf("ो", "े", "्", "ि", "ु", "प", "र", "क", "त", "च"),
                listOf("ं", "म", "न", "व", "ल", "स", "य", "श")
            )
            KeyboardLayoutType.HEBREW -> Triple(
                listOf("ק", "ר", "א", "ט", "ו", "ן", "ם", "פ"),
                listOf("ש", "ד", "ג", "כ", "ע", "י", "ח", "ל", "ך", "ף"),
                listOf("ז", "ס", "ב", "ה", "נ", "מ", "צ", "ת", "ץ")
            )
            else -> Triple(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "c", "v", "b", "n", "m")
            )
        }
    }
}
