package com.pence.klavye

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.LruCache
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

private fun Context.dp(n: Number) = (n.toFloat() * resources.displayMetrics.density).toInt()
private fun Context.dugme(g: Gorunum, id: Int, ad: String, tik: () -> Unit) = ImageView(this).apply { setImageResource(id); setColorFilter(g.yazi); contentDescription = ad; scaleType = ImageView.ScaleType.CENTER_INSIDE; setPadding(dp(13), dp(11), dp(13), dp(11)); background = RippleDrawable(ColorStateList.valueOf(0x33888888), null, GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(14).toFloat() }); setOnClickListener { tik() } }

/** Emoji, çıkartma ve pano için ortak kabuk: altta ABC, sekmeler ve silme. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class Panel(c: Context, private val g: Gorunum, private val kapat: () -> Unit, private val sil: () -> Unit) : LinearLayout(c) {
    val icerik = android.widget.FrameLayout(c); val sekme = LinearLayout(c); private val el = Handler(Looper.getMainLooper())
    init {
        orientation = VERTICAL; setBackgroundColor(g.zemin); addView(icerik, LayoutParams(-1, 0, 1f))
        val alt = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(if (g.id == "forma") 0xFFC4C4C8.toInt() else 0xFF000000.toInt()) }
        alt.addView(c.dugme(g, R.drawable.i_abc, "Klavyeye dön", kapat), LayoutParams(c.dp(58), -1)); alt.addView(sekme, LayoutParams(0, -1, 1f))
        alt.addView(c.dugme(g, R.drawable.i_sil, "Sil") {}.apply { val tek = object : Runnable { override fun run() { sil(); el.postDelayed(this, 70) } }; setOnTouchListener { _, e -> when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { sil(); el.postDelayed(tek, 400) }; MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> el.removeCallbacks(tek) }; true } }, LayoutParams(c.dp(58), -1))
        addView(alt, LayoutParams(-1, c.dp(48)))
    }
    fun bos(s: String) = TextView(context).apply { text = s; setTextColor(g.soluk); textSize = 15f; gravity = Gravity.CENTER; setPadding(context.dp(30), 0, context.dp(30), 0) }

    fun emoji(a: Ayarlar, resim: (String, Boolean) -> Unit, yap: () -> Unit, sec: (String) -> Unit) {
        val iz = GridView(context).apply { numColumns = 9; verticalSpacing = context.dp(2); isVerticalScrollBarEnabled = false; selector = GradientDrawable(); setPadding(context.dp(6), context.dp(8), context.dp(6), 0); clipToPadding = false }
        icerik.addView(iz); val ozel = listOf("+") + benimkiler(context) + (OZEL1.drop(17) + OZEL1.take(17) + OZEL2).map { it.first }
        val ad = listOf("ozel" to R.drawable.i_ozel, "bjk" to R.drawable.i_yildiz, "son" to R.drawable.i_son) + EMOJI.map { it.first to resources.getIdentifier("i_" + it.first, "drawable", context.packageName) }; val d = ArrayList<ImageView>()
        fun ac(i: Int) { iz.onItemLongClickListener = null; d.forEachIndexed { j, v -> v.alpha = if (i == j) 1f else .4f }; a.p.edit().putInt("emojiSekme", i).apply()
            if (i == 0) { iz.numColumns = 6
                iz.adapter = object : BaseAdapter() { override fun getCount() = ozel.size; override fun getItem(p: Int) = ozel[p]; override fun getItemId(p: Int) = p.toLong()
                    override fun getView(p: Int, v: View?, u: ViewGroup): View = ((v as? ImageView) ?: ImageView(context).apply { layoutParams = android.widget.AbsListView.LayoutParams(-1, context.dp(58)) }).apply { val x = ozel[p]; if (x == "+") { setImageResource(R.drawable.i_arti); setColorFilter(g.soluk); setPadding(context.dp(15), context.dp(15), context.dp(15), context.dp(15)); contentDescription = "Kendi emojini yap" } else { clearColorFilter(); setPadding(context.dp(3), context.dp(3), context.dp(3), context.dp(3)); setImageBitmap(kucuk.get(x) ?: cikartmaAc(context, x).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 3 }) }?.also { kucuk.put(x, it) }); contentDescription = adi(x) } } }
                iz.setOnItemClickListener { _, _, p, _ -> if (ozel[p] == "+") yap() else resim(ozel[p], false) }; iz.setOnItemLongClickListener { _, _, p, _ -> if (ozel[p] != "+") resim(ozel[p], true); true }; return }
            if (i == 1) { iz.numColumns = 3
                iz.adapter = object : BaseAdapter() { override fun getCount() = BJK_YAZI.size; override fun getItem(p: Int) = BJK_YAZI[p]; override fun getItemId(p: Int) = p.toLong()
                    override fun getView(p: Int, v: View?, u: ViewGroup): View = ((v as? TextView) ?: TextView(context).apply { gravity = Gravity.CENTER; setTextColor(g.yazi); maxLines = 2; setPadding(context.dp(6), 0, context.dp(6), 0); background = android.graphics.drawable.InsetDrawable(GradientDrawable().apply { setColor(g.tus); cornerRadius = context.dp(14).toFloat() }, context.dp(3)); layoutParams = android.widget.AbsListView.LayoutParams(-1, context.dp(52)) }).apply { text = BJK_YAZI[p]; textSize = if (BJK_YAZI[p].any { it.isLetter() }) 13f else 21f } }
                iz.setOnItemClickListener { _, _, p, _ -> sec(BJK_YAZI[p]) }; return }
            iz.numColumns = 9; val l = if (i == 2) a.son else EMOJI[i - 3].second
            iz.adapter = object : BaseAdapter() { override fun getCount() = l.size; override fun getItem(p: Int) = l[p]; override fun getItemId(p: Int) = p.toLong()
                override fun getView(p: Int, v: View?, u: ViewGroup): View = ((v as? TextView) ?: TextView(context).apply { textSize = 25f; gravity = Gravity.CENTER; setTextColor(g.yazi); layoutParams = android.widget.AbsListView.LayoutParams(-1, context.dp(44)) }).apply { text = l[p] } }
            iz.setOnItemClickListener { _, _, p, _ -> sec(l[p]); if (i != 2) a.son = listOf(l[p]) + a.son.filter { it != l[p] } } }
        ad.forEachIndexed { i, (s, r) -> val b = context.dugme(g, r, s) { ac(i) }.apply { setPadding(0, context.dp(14), 0, context.dp(14)) }; d += b; sekme.addView(b, LayoutParams(0, -1, 1f)) }
        ac(a.p.getInt("emojiSekme", 0).coerceIn(0, EMOJI.size + 2))
    }
    fun cikartma(sec: (String) -> Unit) {
        val l = CIKARTMALAR; val iz = GridView(context).apply { numColumns = 4; isVerticalScrollBarEnabled = false; selector = GradientDrawable(); setPadding(context.dp(8), context.dp(10), context.dp(8), 0); clipToPadding = false; verticalSpacing = context.dp(6) }; icerik.addView(iz)
        iz.adapter = object : BaseAdapter() { override fun getCount() = l.size; override fun getItem(p: Int) = l[p]; override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, v: View?, u: ViewGroup): View = ((v as? ImageView) ?: ImageView(context).apply { layoutParams = android.widget.AbsListView.LayoutParams(-1, context.dp(84)); setPadding(context.dp(4), context.dp(4), context.dp(4), context.dp(4)) }).apply { setImageBitmap(onb.get(l[p].first) ?: cikartmaAc(context, l[p].first).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }!!.also { onb.put(l[p].first, it) }); contentDescription = adi(l[p].first) } }
        iz.setOnItemClickListener { _, _, p, _ -> sec(l[p].first) }
        sekme.gravity = Gravity.CENTER; sekme.addView(TextView(context).apply { text = "Çıkartmalar"; setTextColor(g.soluk); textSize = 14f })
    }
    fun pano(igneli: List<String>, l: List<String>, temizle: () -> Unit, igne: (String) -> Unit, sec: (String) -> Unit) {
        val t = igneli + l.filter { it !in igneli }
        if (t.isEmpty()) icerik.addView(bos("Kopyaladığın yazılar burada durur, klavye yeniden başlayınca silinir. Kalmasını istediğini iğneyle sabitle."), android.widget.FrameLayout.LayoutParams(-1, -1))
        else { val v = ListView(context).apply { divider = null; selector = GradientDrawable(); setPadding(context.dp(10), context.dp(8), context.dp(10), 0); clipToPadding = false }; icerik.addView(v)
            v.adapter = object : BaseAdapter() { override fun getCount() = t.size; override fun getItem(p: Int) = t[p]; override fun getItemId(p: Int) = p.toLong()
                override fun getView(p: Int, e: View?, u: ViewGroup): View = LinearLayout(context).apply { setPadding(0, context.dp(4), 0, context.dp(4)); gravity = Gravity.CENTER_VERTICAL
                    addView(TextView(context).apply { text = t[p]; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; textSize = 15f; setTextColor(g.yazi); setPadding(context.dp(16), context.dp(12), context.dp(16), context.dp(12)); background = GradientDrawable().apply { setColor(g.tus); cornerRadius = context.dp(16).toFloat() }; setOnClickListener { sec(t[p]) } }, LayoutParams(0, -2, 1f))
                    addView(context.dugme(g, if (t[p] in igneli) R.drawable.i_igneli else R.drawable.i_igne, if (t[p] in igneli) "Sabitlemeyi kaldır" else "Sabitle") { igne(t[p]) }, LayoutParams(context.dp(50), context.dp(46))) } } }
        sekme.gravity = Gravity.CENTER; sekme.addView(TextView(context).apply { text = if (l.isEmpty()) "Pano" else "Sabitlenmeyenleri temizle"; setTextColor(g.soluk); textSize = 14f; setPadding(context.dp(20), context.dp(10), context.dp(20), context.dp(10)); if (l.isNotEmpty()) setOnClickListener { temizle() } })
    }
    private fun karo(simge: Int, ad: String, tik: () -> Unit) = LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER; background = RippleDrawable(ColorStateList.valueOf(0x44888888), GradientDrawable().apply { setColor(g.tus); cornerRadius = context.dp(18).toFloat() }, null); contentDescription = ad; setOnClickListener { tik() }
        addView(ImageView(context).apply { setImageResource(simge); setColorFilter(g.yazi) }, LayoutParams(context.dp(23), context.dp(23))); addView(TextView(context).apply { text = ad; textSize = 12.5f; setTextColor(g.yazi); gravity = Gravity.CENTER; maxLines = 1; setPadding(0, context.dp(5), 0, 0) }) }
    private fun izgara(l: List<View>, kol: Int) { val v = LinearLayout(context).apply { orientation = VERTICAL; setPadding(context.dp(6), context.dp(8), context.dp(6), context.dp(4)) }; icerik.addView(v, android.widget.FrameLayout.LayoutParams(-1, -1)); l.chunked(kol).forEach { s -> val r = LinearLayout(context); v.addView(r, LayoutParams(-1, 0, 1f)); repeat(kol) { i -> r.addView(s.getOrNull(i) ?: View(context), LayoutParams(0, -1, 1f).apply { setMargins(context.dp(4), context.dp(4), context.dp(4), context.dp(4)) }) } } }
    fun menu(ses: Boolean, sec: (String) -> Unit) {
        val l = listOfNotNull(Triple("boyut", R.drawable.i_boyut, "Boyut"), Triple("tekel", R.drawable.i_tekel, "Tek el"), Triple("duzen", R.drawable.i_duzen, "Düzenle"), Triple("pano", R.drawable.i_pano, "Pano"), Triple("cikartma", R.drawable.i_cikartma, "Çıkartma"), Triple("emoji", R.drawable.i_emoji, "Emoji"), Triple("gorunum", R.drawable.i_kalp, "Görünüm"), Triple("rakam", R.drawable.i_abc, "Rakam satırı"), if (ses) Triple("ses", R.drawable.i_mik, "Sesle yaz") else null, Triple("klavyesec", R.drawable.i_sag, "Klavye seç"), Triple("ayar", R.drawable.i_ayar, "Ayarlar"))
        izgara(l.map { (k, i, ad) -> karo(i, ad) { sec(k) } }, 4); sekme.gravity = Gravity.CENTER; sekme.addView(TextView(context).apply { text = "Araçlar"; setTextColor(g.soluk); textSize = 14f })
    }
    fun duzen(yap: (String) -> Boolean) {
        var sec: View? = null; fun t(k: String, i: Int, ad: String) = karo(i, ad) { val s = yap(k); sec?.alpha = if (s) .55f else 1f }
        sec = t("sec", R.drawable.i_sec, "Seç"); izgara(listOf(t("bas", R.drawable.i_bas, "Başa"), t("yukari", R.drawable.i_yukari, "Yukarı"), t("sonu", R.drawable.i_sonu, "Sona"), t("kopya", R.drawable.i_kopya, "Kopyala"), t("sol", R.drawable.i_sol, "Sola"), sec!!, t("sag", R.drawable.i_sag, "Sağa"), t("yapistir", R.drawable.i_yapistir, "Yapıştır"), t("tumu", R.drawable.i_sec, "Tümünü seç"), t("asagi", R.drawable.i_asagi, "Aşağı"), t("kes", R.drawable.i_kes, "Kes")), 4)
        sekme.gravity = Gravity.CENTER; sekme.addView(TextView(context).apply { text = "Yazı düzenleme"; setTextColor(g.soluk); textSize = 14f })
    }
    companion object { private val onb = LruCache<String, android.graphics.Bitmap>(20); private val kucuk = LruCache<String, android.graphics.Bitmap>(90) }
}
