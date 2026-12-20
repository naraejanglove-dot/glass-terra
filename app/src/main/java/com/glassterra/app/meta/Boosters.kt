package com.glassterra.app.meta

import com.glassterra.core.BoosterKind
import com.glassterra.core.Rules

/** 부스터 한 종류의 표시 정보. */
data class BoosterInfo(
    val kind: BoosterKind,
    val name: String,
    val shortName: String,
    val description: String,
)

/**
 * 부스터 재고·충전 규칙 (Phase 3, Android 의존 없는 순수 Kotlin).
 *
 * - 부스터는 기기에 재고로 쌓이고, 스테이지에 들고 들어가 쓴다(무료 지급분은 [com.glassterra.core.StageConfig.scissorStart] 등).
 * - 물방울 [DROPLET_COST] 개로 1개를 충전할 수 있고, 재고는 [MAX_STOCK] 개까지 쌓인다.
 * - 스테이지 첫 클리어 보상([com.glassterra.core.StageConfig.scissorReward] 등)으로도 늘어난다.
 */
object Boosters {
    const val DROPLET_COST = Rules.BOOSTER_RECHARGE_DROPLETS
    const val MAX_STOCK = 9

    val ALL: List<BoosterInfo> = listOf(
        BoosterInfo(
            kind = BoosterKind.SCISSORS,
            name = "가지치기 가위",
            shortName = "가위",
            description = "선택한 스택을 통째로 비워요 · 봉인 칸 불가 · 이동 소모 없음",
        ),
        BoosterInfo(
            kind = BoosterKind.REFRESH,
            name = "트레이 새로고침",
            shortName = "새로고침",
            description = "트레이 3장을 새 타일로 교체해요 · 연달아 사용 불가 · 이동 소모 없음",
        ),
    )

    fun info(kind: BoosterKind): BoosterInfo = ALL.first { it.kind == kind }

    /** 물방울로 1개 충전 가능한가(재고 상한 미만). */
    fun canRecharge(stock: Int): Boolean = stock in 0 until MAX_STOCK
}
