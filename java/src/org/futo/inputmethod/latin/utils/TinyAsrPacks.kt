package org.futo.inputmethod.latin.utils

/**
 * The tinyasr model packs, and which one writes a keyboard's language. A pack holds one language or
 * a few related ones, so adding a second language of a pack already on the phone needs nothing
 * new. Free of Android so it can be unit tested.
 */
object TinyAsrPacks {
    /** The Hugging Face revision the sizes and checksums below belong to. */
    const val REVISION = "0b8ad96c026b90e3d47e20fa2b3d7b0c87a68239"

    /** Silero's voice detector, which every pack is used with; SHA-256 of the unzipped file. */
    const val VAD_SHA256 = "f6f4407b41e05e277e7f5cfd9b9ae957b1dfe763c6076a934734c0b448e09b31"

    /**
     * [downloadBytes] is the size of the gzip file, [sha256] that of the model once unzipped, so a
     * file a browser has already unzipped is recognised too. [codes] are the model's own.
     */
    data class Pack(
        val id: String,
        val downloadBytes: Long,
        val sha256: String,
        val codes: List<String>,
        val builtIn: Boolean = false
    ) {
        val downloadUrl: String
            get() = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/$REVISION/models/$id.tzf.gz?download=true"
    }

    /** The pack that writes a language, and the code to force it to. */
    data class Choice(val pack: Pack, val code: String)

    val all: List<Pack> = listOf(
        Pack("hi-mr-ur", 31845582L,
            "8b936c34c4aa1857425c016e5e304db87419129d3509835fd539ade5ddd4a133",
            listOf("hi", "hi-Deva", "mr", "mr-Deva", "ur"), builtIn = true),
        Pack("en-ru-uk", 33400935L,
            "78ab8bfdf294829dcc804ec9403283bb9ce4e69483ea59812c49ea5934b7ee69",
            listOf("en", "ru", "uk"), builtIn = true),
        Pack("am", 36730123L,
            "a055c0c0e7b50a5ee20f1a7185f8da096138e3f6f863abac93cb2eae8f4b59e6",
            listOf("am")),
        Pack("ar", 31288180L,
            "9d7104277ee5cb5e6e2b66ad135ea1eea841ea43b1eb4108227e1ad47bcfaf41",
            listOf("ar", "ar-EG", "ar-Levantine", "ar-Gulf", "ar-IQ", "ar-MA", "ar-DZ", "ar-TN", "ar-LY", "ar-SD", "ar-YE", "ar-MR")),
        Pack("be", 36771925L,
            "9a7deed4e0a6d5e9a6c700b4f50a450fccd0866c13aebea8cd6600aca3491e40",
            listOf("be")),
        Pack("bg-sr-hr-bs-sl-mk", 36792910L,
            "e368b3d48c6cf6d33f7b601eda3eed32c29240ac84ee03950daedcc41e4f9eb3",
            listOf("bg", "sr", "sr_latn", "hr", "bs", "sl", "mk")),
        Pack("el", 35845004L,
            "1812d4438bf59356ffc03658f2a6889b59a7dec00269f3735a0c7465e55c5c6a",
            listOf("el")),
        Pack("en-es-it-pt", 32201841L,
            "93d31b5893148bc52012611ad0075fd84d1b51eee5b32bac8fca39fa1c8afdf3",
            listOf("es", "it", "pt")),
        Pack("en-km", 30127841L,
            "5ab914b9d8e694ebfbb97483e732b0988ba2921baf4d36ce65f75182ca8d92d1",
            listOf("km")),
        Pack("fa", 35815690L,
            "a80a02ad9ebf8d07b44ab748f7117a76406dab060b4db24d919095e4aab18d8e",
            listOf("fa")),
        Pack("fr-de", 32274593L,
            "18d414e8063fc51930fde88790432d1072043f8a23962c494371471d3cdbb4dc",
            listOf("fr", "de")),
        Pack("gu-bn-pa-si-or-as", 38290793L,
            "51e11a0bd0b8f4d5ca1f5fd30211fb9f5f06e9de6a19a7a14af079e7c96bbab1",
            listOf("gu", "bn", "pa", "si", "or", "as")),
        Pack("he", 37799563L,
            "5e31c234cc34fa53237b0064ddf077f2d82379948b7897390817b63c9e6e02bf",
            listOf("he")),
        Pack("hu-fi-et", 37774766L,
            "0195c174615b8ebf537631b4d7e701afccb4267fbca371d0db6b58ab89790566",
            listOf("hu", "fi", "et")),
        Pack("id-ms", 31307736L,
            "6cf71c6dff66da4e56b82cba4aa1b2042674cd3da3ba599e84e9fdf9b3533b3b",
            listOf("id", "ms")),
        Pack("ja", 38764152L,
            "a26b9d0a81371d26fd8bb53feff6488051496d9843da86a74f5838dc560b6da8",
            listOf("ja", "ja-Hira", "ja-Kana")),
        Pack("ka-hy", 36813389L,
            "597b4283e5d0656afa6442e6e01d080370b4706e089fc518c429cc75a971d2df",
            listOf("ka", "hy")),
        Pack("kk-ky", 37766858L,
            "10a4794ec58ad81a25be9e41e15c06f7a0e8fb567091730cdf69309a50a094fd",
            listOf("kk", "ky")),
        Pack("ko", 37771646L,
            "e35c44fd5da9f41daed7a7a2f18ef5cf3c00946a828de698258a28dce367dc4b",
            listOf("ko")),
        Pack("ku", 36787158L,
            "0c0a05fb7876b20ebe3abbe58ccddf56f2294561bd75ee175e4a8939f26d20ca",
            listOf("ku-Kurmanji", "ku-Sorani")),
        Pack("lt-lv", 36807639L,
            "6b9cd898258b9e7eef85879e0b41a2af56e91ca6975aa5a570ef3e5f3b388148",
            listOf("lt", "lv")),
        Pack("mn", 36715471L,
            "499b413f1e53cedb90c535c62ed024622130e67bfe0762fcf4b8a075b583d32d",
            listOf("mn")),
        Pack("my", 35838550L,
            "98a6517d220300f8fe9ff2a40b54097a0157149f2efbdf3bc453377b4c65ea09",
            listOf("my")),
        Pack("nl-sv-no-da-is-af", 38278216L,
            "e1e95c3cee91f2c3f812ef772588260b91312858924b791976af831baa1604be",
            listOf("nl", "sv", "no-Bokmål", "no-Nynorsk", "da", "is", "af")),
        Pack("pl-cs-sk", 31813763L,
            "85fe86f3c4dd21c290d8e564def1b3c0b45c92590a39f17baf3205d16189ca84",
            listOf("pl", "cs", "sk")),
        Pack("ro-sq", 36809390L,
            "4e87e1938a0ec5c6e709c9e8188cb206e70c85abaa02097ce4ea2d7e6da335bf",
            listOf("ro", "sq")),
        Pack("ta-te-kn-ml", 38749394L,
            "f00f25e36f8c93b2fa5dc013551082da6084efc23154eab9f60aaf35500659e4",
            listOf("ta", "te", "kn", "ml")),
        Pack("tg", 36742394L,
            "1b08f1e609a6d5f92e7f1e38ef9177318736edba49846278df07078a0ae0fd21",
            listOf("tg")),
        Pack("th-lo", 36804870L,
            "2d80ed75a6ac3e7e7bf7a584f8ec3c879e82f100e5d0a5559147623e1764a42e",
            listOf("th", "lo")),
        Pack("tk", 36778359L,
            "949368e54cf9627e7efb169359b4efbc371a05f72db30a0065d5cb939d579fac",
            listOf("tk")),
        Pack("tr-az", 31313496L,
            "7026d94521e77c9a85daa14a24a5b255cb27fce9455de2bb4d1c92a3ff2cd3e6",
            listOf("tr", "az")),
        Pack("tt-ba", 37754681L,
            "ec7282b816c9a8f2086b3ca97ee88a585f14b576c27fed3679b79039700b326c",
            listOf("tt", "ba")),
        Pack("uz", 34192838L,
            "1d792a998e99f902e9fb5222efcbf9c0672bcd933f7b547f796dc5e29586058a",
            listOf("uz-Latn", "uz-Latin-Russian", "uz-Cyrl")),
        Pack("vi", 36794068L,
            "6c4f2ad58ad6444bae8c636c98d0ed6ef8305f266bac5769d948dcb366ade31f",
            listOf("vi")),
        Pack("yue", 39728127L,
            "a1976fee77ded43003a17bfd6c77645b264c79b3d09543e2bb07d26fa648132c",
            listOf("yue")),
        Pack("zh", 37248428L,
            "77e634e6b16298862169df056b9f279dc9d4fd13f982eccc4f690c86a35e1bdd",
            listOf("zh-Hans", "zh-Hant"))
    )

    /**
     * The choice for a keyboard locale, or null if tinyasr doesn't have the language.
     * [language], [script] and [country] are the parts of a java.util.Locale.
     */
    fun choose(language: String, script: String = "", country: String = ""): Choice? {
        val code = when (language) {
            "zh" -> if (script == "Hant" || (script != "Hans" && country in setOf("TW", "HK", "MO"))) "zh-Hant" else "zh-Hans"
            "uz" -> if (script == "Cyrl") "uz-Cyrl" else "uz-Latn"
            "sr" -> if (script == "Latn") "sr_latn" else "sr"
            "no", "nb" -> "no-Bokmål"
            "nn" -> "no-Nynorsk"
            "ku" -> "ku-Kurmanji"
            "ckb" -> "ku-Sorani"
            "iw" -> "he"
            "in" -> "id"
            else -> language
        }
        val pack = all.firstOrNull { code in it.codes } ?: return null
        return Choice(pack, code)
    }
}
