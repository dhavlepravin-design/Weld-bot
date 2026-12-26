package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.DoorConfig
import com.example.model.FoldCombination
import com.example.model.FoldType
import com.example.model.SectionConfig

@Entity(tableName = "door_designs")
data class DoorDesignEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val heightMm: Double,
    val widthMm: Double,
    val combinationCode: String,
    val leftStileFold: String,
    val leftStileReverseFold: String,
    val leftStileWidthMm: Double,
    val rightStileFold: String,
    val rightStileReverseFold: String,
    val rightStileWidthMm: Double,
    val topRailFold: String,
    val topRailReverseFold: String,
    val topRailWidthMm: Double,
    val bottomRailFold: String,
    val bottomRailReverseFold: String,
    val bottomRailWidthMm: Double,
    val centreEnabled: Boolean,
    val centreFold: String,
    val centreReverseFold: String,
    val centreWidthMm: Double,
    val weldSpeedMmPerS: Double,
    val stitchWeldMm: Double,
    val stitchGapMm: Double,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
) {
    fun toDoorConfig(): DoorConfig = DoorConfig(
        heightMm = heightMm,
        widthMm = widthMm,
        combination = FoldCombination.fromCode(combinationCode),
        leftStile = SectionConfig("left_stile", "Left Stile", FoldType.fromCode(leftStileFold), FoldType.fromCode(leftStileReverseFold), leftStileWidthMm),
        rightStile = SectionConfig("right_stile", "Right Stile", FoldType.fromCode(rightStileFold), FoldType.fromCode(rightStileReverseFold), rightStileWidthMm),
        topRail = SectionConfig("top_rail", "Top Rail", FoldType.fromCode(topRailFold), FoldType.fromCode(topRailReverseFold), topRailWidthMm),
        bottomRail = SectionConfig("bottom_rail", "Bottom Rail", FoldType.fromCode(bottomRailFold), FoldType.fromCode(bottomRailReverseFold), bottomRailWidthMm),
        centreEnabled = centreEnabled,
        centreSection = SectionConfig("centre", "Centre Member", FoldType.fromCode(centreFold), FoldType.fromCode(centreReverseFold), centreWidthMm),
        weldSpeedMmPerS = weldSpeedMmPerS,
        stitchWeldMm = stitchWeldMm,
        stitchGapMm = stitchGapMm,
    )

    companion object {
        fun fromDoorConfig(name: String, config: DoorConfig): DoorDesignEntity = DoorDesignEntity(
            name = name.trim(),
            heightMm = config.heightMm,
            widthMm = config.widthMm,
            combinationCode = config.combination.code,
            leftStileFold = config.leftStile.frontFold.code,
            leftStileReverseFold = config.leftStile.reverseFold.code,
            leftStileWidthMm = config.leftStile.widthMm,
            rightStileFold = config.rightStile.frontFold.code,
            rightStileReverseFold = config.rightStile.reverseFold.code,
            rightStileWidthMm = config.rightStile.widthMm,
            topRailFold = config.topRail.frontFold.code,
            topRailReverseFold = config.topRail.reverseFold.code,
            topRailWidthMm = config.topRail.widthMm,
            bottomRailFold = config.bottomRail.frontFold.code,
            bottomRailReverseFold = config.bottomRail.reverseFold.code,
            bottomRailWidthMm = config.bottomRail.widthMm,
            centreEnabled = config.centreEnabled,
            centreFold = config.centreSection.frontFold.code,
            centreReverseFold = config.centreSection.reverseFold.code,
            centreWidthMm = config.centreSection.widthMm,
            weldSpeedMmPerS = config.weldSpeedMmPerS,
            stitchWeldMm = config.stitchWeldMm,
            stitchGapMm = config.stitchGapMm,
        )
    }
}
