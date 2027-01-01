package com.pence.klavye

/** Tuşun işi. */
enum class Is { HARF, SHIFT, SIL, SAYFA, EMOJI, BOSLUK, ENTER }
class Tus(val is_: Is, val yazi: String = "", val alt: String = "", val en: Float = 1f, val sayfa: Int = 0) { var x = 0f; var y = 0f; var w = 0f; var h = 0f }

private fun sira(s: String, uzun: Map<Char, String> = emptyMap(), ust: String = "") = s.mapIndexed { i, c -> Tus(Is.HARF, c.toString(), (ust.getOrNull(i)?.toString() ?: "") + (uzun[c] ?: "")) }
private val UZUN = mapOf('a' to "âà@", 'e' to "éè€", 'ı' to "îi", 'i' to "îı", 'o' to "ôö", 'u' to "ûü", 's' to "#ß", 'c' to "'ç", 'g' to "ğ", 'n' to "~ñ", 'k' to "(", 'l' to ")", 'd' to "-", 'f' to "_", 'h' to "+", 'j' to "&", 'z' to "*", 'x' to "\"", 'v' to ":", 'b' to ";", 'm' to "!", 'ö' to "?", 'ç' to "/")

/** sayfa 0 harfler, 1 ve 2 işaretler. */
fun duzen(sayfa: Int, rakam: Boolean, yer: Int): List<List<Tus>> {
    val o = ArrayList<List<Tus>>()
    when (sayfa) {
        0 -> { if (rakam) o += sira("1234567890")
            o += sira("qwertyuıopğü", UZUN, if (rakam) "" else "1234567890"); o += sira("asdfghjklşi", UZUN)
            o += listOf(Tus(Is.SHIFT, en = 1.45f)) + sira("zxcvbnmöç", UZUN) + Tus(Is.SIL, en = 1.45f) }
        1 -> { o += sira("1234567890", mapOf('1' to "½¹", '2' to "²", '3' to "³", '0' to "°")); o += sira("@#₺&_-()=%", mapOf('₺' to "$€£", '-' to "–—", '(' to "[{<", ')' to "]}>", '=' to "≈≠", '%' to "‰"))
            o += listOf(Tus(Is.SAYFA, "{&=", en = 1.45f, sayfa = 2)) + sira("\"*':;/!?", mapOf('"' to "“”«»", '\'' to "‘’", '*' to "•×", '/' to "\\÷", '!' to "¡", '?' to "¿")) + Tus(Is.SIL, en = 1.45f) }
        else -> { o += sira("+×÷=/_<>[]"); o += sira("{}|\\~`^°•$"); o += listOf(Tus(Is.SAYFA, "123", en = 1.45f, sayfa = 1)) + sira("€£¥²³√πµ") + Tus(Is.SIL, en = 1.45f) }
    }
    val abc = if (sayfa == 0) Tus(Is.SAYFA, "?123", en = 1.5f, sayfa = 1) else Tus(Is.SAYFA, "ABC", en = 1.5f, sayfa = 0)
    val sol = when (yer) { 1 -> Tus(Is.HARF, "@"); 2 -> Tus(Is.HARF, "/"); else -> Tus(Is.HARF, ",", "'\"") }
    o += listOf(abc, sol, Tus(Is.EMOJI), Tus(Is.BOSLUK, " ", en = if (yer == 0) 4.9f else 3.9f)) + (if (yer == 0) emptyList() else listOf(Tus(Is.HARF, ".com"))) + listOf(Tus(Is.HARF, ".", "?!,:;…"), Tus(Is.ENTER, en = 1.6f))
    return o
}

/** Sayı girilen kutular için iri tuşlu düzen. */
fun sayiDuzeni(telefon: Boolean): List<List<Tus>> = listOf(
    listOf("1", "2", "3", if (telefon) "+" else "-"), listOf("4", "5", "6", if (telefon) "*" else "/"), listOf("7", "8", "9", if (telefon) "#" else ":")
).map { r -> r.mapIndexed { i, s -> Tus(Is.HARF, s, en = if (i == 3) .8f else 1f) } } + listOf(listOf(Tus(Is.SIL), Tus(Is.HARF, "0", "+"), Tus(Is.HARF, if (telefon) " " else ",", "."), Tus(Is.ENTER, en = .8f)))

val EMOJI = listOf(
    "yuz" to "😀 😃 😄 😁 😆 😅 😂 🤣 🥲 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥸 🤩 🥳 😏 😒 😞 😔 😟 😕 🙁 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😱 😨 😰 😥 😓 🤗 🤔 🫣 🤭 🫢 🤫 🤥 😶 😐 😑 😬 🙄 😯 😦 😧 😮 😲 🥱 😴 🤤 😪 😵 🤐 🥴 🤢 🤮 🤧 😷 🤒 🤕 🤑 🤠 😈 👿 👻 💀 👽 🤖 🎃 😺 😸 😹 😻 😼 🙀 😿",
    "el" to "👋 🤚 🖐 ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🫰 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 🫶 👐 🤲 🤝 🙏 ✍️ 💪 🦾 👀 👁 🧠 🫀 👂 👃 👄 👶 🧒 👦 👧 🧑 👨 👩 🧔 👴 👵 🙍 🙎 🙅 🙆 💁 🙋 🙇 🤦 🤷 👮 👷 👨‍🎓 👨‍🏫 👨‍🔧 👨‍💻 👨‍🍳 🤵 👰 🏃 🚶 💃 🕺 👫 👨‍👩‍👦",
    "doga" to "🦅 🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🐤 🦆 🦉 🐺 🐴 🦄 🐝 🦋 🐌 🐞 🐢 🐍 🐙 🐟 🐬 🐳 🦈 🐘 🐫 🐑 🐐 🐈 🌵 🎄 🌲 🌳 🌴 🌱 🌿 🍀 🍁 🍂 🌷 🌹 🌺 🌸 🌼 🌻 🌞 🌝 🌚 🌙 ⭐ 🌟 ✨ ⚡ 🔥 💥 ☀️ 🌤 ⛅ 🌧 ⛈ ❄️ ⛄ 💨 💧 ☔ 🌊 🌈 🌍",
    "yemek" to "☕ 🍵 🧋 🥤 🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🫐 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🥑 🌶 🥒 🥕 🌽 🧄 🧅 🥔 🥐 🍞 🥖 🧀 🥚 🍳 🥞 🥓 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🌮 🌯 🥙 🥗 🍝 🍜 🍲 🍚 🍤 🍣 🍦 🍩 🍪 🎂 🍰 🍫 🍬 🍭 🍯 🥛 🧂 🍴",
    "spor" to "⚽ 🏀 🏈 🎾 🏐 🎱 🏓 🏸 🥅 🏹 🥊 🥋 🎽 ⛸ 🎿 🏋️ 🤸 🏊 🚴 🏆 🥇 🥈 🥉 🏅 🎖 🎫 🎪 🎭 🎨 🎬 🎤 🎧 🎹 🥁 🎷 🎺 🎸 🎻 🎲 ♟ 🎯 🎳 🎮 🚗 🚕 🚌 🏎 🚓 🚑 🚒 🚚 🚜 🛵 🏍 🚲 ✈️ 🚀 🚁 ⛵ 🚢 🏠 🏫 🏢 🕌 🕋 🗽 🗼 🏖 ⛰ 🏟",
    "esya" to "💡 📱 💻 ⌨️ 🖥 🖨 🖱 💾 📷 📹 📞 📺 📻 ⏰ ⌛ 🔋 🔌 🔦 🧯 💸 💵 💳 💎 ⚖️ 🔧 🔨 🛠 ⛏ 🔩 ⚙️ 🧲 🔬 🔭 📡 💊 🧪 🌡 🧹 🛒 🎁 🎈 🎉 🎊 ✉️ 📩 📦 📅 📈 📊 📋 📌 📍 📎 ✂️ 📏 📐 🖊 ✏️ 📝 📚 📖 🔖 🔍 🔒 🔓 🔑 🚪 🛏 🚿 👕 👖 👟 🎒 👓 🕶 ⌚ 👑",
    "kalp" to "🖤 🤍 ❤️ 🧡 💛 💚 💙 💜 🤎 💔 ❤️‍🔥 💕 💞 💓 💗 💖 💘 💝 💯 ✅ ❌ ⭕ 🚫 ❗ ❓ ‼️ ⚠️ 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪ 🟤 ◼️ ◻️ ▶️ ⏸ ⏩ ⏪ 🔁 🔀 ➕ ➖ ➗ ✖️ ♾ 💲 ➡️ ⬅️ ⬆️ ⬇️ 🔔 🔕 🔊 🔇 💬 💭 🕐 🆗 🆕 🆓 🔝 🏁 🚩 🏴 🏳️ 🇹🇷",
).map { (a, s) -> a to s.split(' ') }

/** Yazının içine giren Beşiktaş dizileri: hepsi her telefonun tanıdığı emojilerden kurulur. */
val BJK_YAZI = listOf("🦅", "🖤", "🤍", "🖤🤍", "🖤🤍🖤🤍", "🦅🖤🤍", "⚫⚪", "⚫⚪⚫⚪", "⬛⬜⬛⬜", "⭐⭐⭐", "1️⃣9️⃣0️⃣3️⃣", "🏴🏳️", "🦅🔥", "🦅⚽", "🦅🏆", "👑🦅", "💪🦅", "🧣🖤🤍", "🥁📣", "🔥🔥🔥", "⚽🥅", "🏟🖤🤍", "🦅🦅🦅", "🖤🦅🤍", "Haydi Kartal 🦅", "Gol gol gol ⚽🦅", "En büyük Beşiktaş 🖤🤍", "Kartal gol gol 🔥", "Siyah ⚫ Beyaz ⚪", "Seviyorum 🖤🤍🦅")
