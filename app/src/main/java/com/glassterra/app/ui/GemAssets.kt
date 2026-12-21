package com.glassterra.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.glassterra.app.R
import com.glassterra.core.TileColor

/**
 * GLASS TERRA v15 — AI 생성 3D 보석 타일 에셋(`res/drawable-nodpi/gem_*.webp`).
 *
 * `images` 로 만든 pointy-top 육각 보석 일러스트 5종(산호·민트·블루·골드·프리즘)을
 * `tools/gem_cutout.py` 로 흰 배경만 지워 RGBA WebP 로 구워 둔 것.
 * 앱 시작 시 [ensure] 로 한 번만 디코딩해 두고, [BoardSpriteCache] 가 타일 크기·수량별
 * 스프라이트를 구울 때 이 비트맵을 재료로 쓴다.
 */
fun gemRes(color: TileColor): Int = when (color) {
    TileColor.CORAL -> R.drawable.gem_coral
    TileColor.MINT -> R.drawable.gem_mint
    TileColor.BLUE -> R.drawable.gem_blue
    TileColor.GOLD -> R.drawable.gem_gold
}

/** 프리즘·특수 유리 보석 타일 리소스. */
fun prismGemRes(): Int = R.drawable.gem_prism

/** v15 보석 에셋 모음 — [TileColor] 별 4종 + 프리즘 1종. */
object GemAssets {

    private val cache = HashMap<Int, ImageBitmap>()
    @Volatile
    private var initialized = false
    private var appContext: Context? = null

    /** 앱 시작 시 한 번 호출한다(이미 디코딩했으면 아무 일도 하지 않는다). */
    fun ensure(context: Context) {
        appContext = context.applicationContext
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            loadAll(appContext!!)
            initialized = true
        }
    }

    private fun loadAll(context: Context) {
        val res = context.resources
        val ids = TileColor.entries.map { gemRes(it) } + prismGemRes()
        for (id in ids) {
            if (cache.containsKey(id)) continue
            val opts = BitmapFactory.Options().apply { inScaled = false }
            BitmapFactory.decodeResource(res, id, opts)?.let { bmp ->
                cache[id] = bmp.asImageBitmap()
            }
        }
    }

    private fun get(id: Int): ImageBitmap? {
        cache[id]?.let { return it }
        if (initialized) return cache[id]
        val ctx = appContext ?: return null
        synchronized(this) {
            if (!initialized) {
                loadAll(ctx)
                initialized = true
            }
        }
        return cache[id]
    }

    /** 색 보석 에셋(없으면 null → 호출부가 기존 Canvas 벡터 보석으로 폴백). */
    fun bitmap(color: TileColor): ImageBitmap? = get(gemRes(color))

    /** 프리즘 보석 에셋. */
    fun prism(): ImageBitmap? = get(prismGemRes())

    /** 디코딩된 에셋 수(5면 전부 준비됨). */
    fun loadedCount(): Int = cache.size
}
