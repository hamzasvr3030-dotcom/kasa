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

    fun emoji(a: Ayarlar, sec: (String) -> Unit) {
        val iz = GridView(context).apply { numColumns = 9; verticalSpacing = context.dp(2); isVerticalScrollBarEnabled = false; selector = GradientDrawable(); setPadding(context.dp(6), context.dp(8), context.dp(6), 0); clipToPadding = false }
        icerik.addView(iz); val ad = listOf("son" to R.drawable.i_son) + EMOJI.map { it.first to resources.getIdentifier("i_" + it.first, "drawable", context.packageName) }; val d = ArrayList<ImageView>()
        fun ac(i: Int) { val l = if (i == 0) a.son else EMOJI[i - 1].second; d.forEachIndexed { j, v -> v.alpha = if (i == j) 1f else .4f }
            iz.adapter = object : BaseAdapter() { override fun getCount() = l.size; override fun getItem(p: Int) = l[p]; override fun getItemId(p: Int) = p.toLong()
                override fun getView(p: Int, v: View?, u: ViewGroup): View = ((v as? TextView) ?: TextView(context).apply { textSize = 25f; gravity = Gravity.CENTER; setTextColor(g.yazi); layoutParams = android.widget.AbsListView.LayoutParams(-1, context.dp(44)) }).apply { text = l[p] } }
            iz.setOnItemClickListener { _, _, p, _ -> sec(l[p]); if (i != 0) a.son = listOf(l[p]) + a.son.filter { it != l[p] } } }
        ad.forEachIndexed { i, (s, r) -> val b = context.dugme(g, r, s) { ac(i) }.apply { setPadding(0, context.dp(14), 0, context.dp(14)) }; d += b; sekme.addView(b, LayoutParams(0, -1, 1f)) }
        ac(if (a.son.size > 5) 0 else 1)
    }
    fun cikartma(sec: (String) -> Unit) {
        val l = CIKARTMALAR; val iz = GridView(context).apply { numColumns = 4; isVerticalScrollBarEnabled = false; selector = GradientDrawable(); setPadding(context.dp(8), context.dp(10), context.dp(8), 0); clipToPadding = false; verticalSpacing = context.dp(6) }; icerik.addView(iz)
        iz.adapter = object : BaseAdapter() { override fun getCount() = l.size; override fun getItem(p: Int) = l[p]; override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, v: View?, u: ViewGroup): View = ((v as? ImageView) ?: ImageView(context).apply { layoutParams = android.widget.AbsListView.LayoutParams(-1, context.dp(84)); setPadding(context.dp(4), context.dp(4), context.dp(4), context.dp(4)) }).apply { setImageBitmap(onb.get(l[p].first) ?: context.assets.open("cikartma/${l[p].first}.webp").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }!!.also { onb.put(l[p].first, it) }); contentDescription = l[p].first.drop(3) } }
        iz.setOnItemClickListener { _, _, p, _ -> sec(l[p].first) }
        sekme.gravity = Gravity.CENTER; sekme.addView(TextView(context).apply { text = "Çıkartmalar"; setTextColor(g.soluk); textSize = 14f })
    }
    fun pano(l: List<String>, temizle: () -> Unit, sec: (String) -> Unit) {
        if (l.isEmpty()) icerik.addView(bos("Kopyaladığın yazılar burada durur. Klavye kapanıp açılınca silinir, hiçbir yere kaydedilmez."), android.widget.FrameLayout.LayoutParams(-1, -1))
        else { val v = ListView(context).apply { divider = null; selector = GradientDrawable(); setPadding(context.dp(10), context.dp(8), context.dp(10), 0); clipToPadding = false }; icerik.addView(v)
            v.adapter = object : BaseAdapter() { override fun getCount() = l.size; override fun getItem(p: Int) = l[p]; override fun getItemId(p: Int) = p.toLong()
                override fun getView(p: Int, e: View?, u: ViewGroup): View = LinearLayout(context).apply { setPadding(0, context.dp(4), 0, context.dp(4)); addView(TextView(context).apply { text = l[p]; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; textSize = 15f; setTextColor(g.yazi); setPadding(context.dp(16), context.dp(12), context.dp(16), context.dp(12)); background = GradientDrawable().apply { setColor(g.tus); cornerRadius = context.dp(16).toFloat() } }, LayoutParams(-1, -2)) } }
            v.setOnItemClickListener { _, _, p, _ -> sec(l[p]) } }
        sekme.gravity = Gravity.CENTER; sekme.addView(TextView(context).apply { text = if (l.isEmpty()) "Pano" else "Panoyu temizle"; setTextColor(g.soluk); textSize = 14f; setPadding(context.dp(20), context.dp(10), context.dp(20), context.dp(10)); if (l.isNotEmpty()) setOnClickListener { temizle() } })
    }
    companion object { private val onb = LruCache<String, android.graphics.Bitmap>(20) }
}
