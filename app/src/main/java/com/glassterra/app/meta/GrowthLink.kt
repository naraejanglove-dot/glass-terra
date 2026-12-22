package com.glassterra.app.meta

/**
 * GLASS TERRA R2 — 퍼즐 클리어 보상 → 화분 성장 → 온실 변화 연결 모델(순수 Kotlin).
 *
 * 클리어로 받은 물방울([droplets])로 지금 바로 키울 수 있는 식물을 찾아, 결과 팝업과 온실 화면이
 * 같은 문구·숫자로 "다음 한 걸음"을 보여 주게 한다.
 */
data class GrowthOpportunity(
    val plantId: String,
    val plantName: String,
    val currentStage: Int,
    val nextStage: Int,
    val cost: Int,
) {
    /** `햇살 고사리 → 새싹 (💧10)` 같은 짧은 한 줄. */
    val shortText: String get() = "$plantName → ${Garden.stageName(nextStage)} (💧$cost)"
}

object GrowthLink {

    /** [plants] 중 지금 물방울로 키울 수 있는 식물 목록(현재 단계 < 개화). */
    fun opportunities(
        plants: List<PlantDef>,
        unlocked: (String) -> Boolean,
        stageOf: (String) -> Int,
        droplets: Int,
    ): List<GrowthOpportunity> = plants.mapNotNull { p ->
        if (!unlocked(p.id)) return@mapNotNull null
        val st = stageOf(p.id).coerceIn(0, Garden.MAX_STAGE)
        val cost = Garden.nextCost(p, st) ?: return@mapNotNull null
        if (droplets < cost) null
        else GrowthOpportunity(p.id, p.name, st, st + 1, cost)
    }

    /** 가장 적은 물방울로 키울 수 있는 다음 성장(없으면 null) — 부족할 때 목표 표시에 쓴다. */
    fun cheapestNext(
        plants: List<PlantDef>,
        unlocked: (String) -> Boolean,
        stageOf: (String) -> Int,
        droplets: Int,
    ): GrowthOpportunity? = plants.mapNotNull { p ->
        if (!unlocked(p.id)) return@mapNotNull null
        val st = stageOf(p.id).coerceIn(0, Garden.MAX_STAGE)
        val cost = Garden.nextCost(p, st) ?: return@mapNotNull null
        GrowthOpportunity(p.id, p.name, st, st + 1, cost)
    }.minByOrNull { if (droplets >= it.cost) -1 else it.cost - droplets }

    /** 물 주기 버튼·안내에 쓰는 짧은 한 줄. 키울 수 있으면 `물 줄 수 있어요 · 이슬방울 종`, 아니면 `다음 성장까지 💧N`. */
    fun growthHintText(opportunities: List<GrowthOpportunity>, next: GrowthOpportunity?, droplets: Int): String =
        when {
            opportunities.isNotEmpty() -> "물 줄 수 있어요 · ${opportunities.first().plantName}"
            next != null -> "다음 성장까지 💧${(next.cost - droplets).coerceAtLeast(0)}"
            else -> "모두 개화했어요"
        }
}
