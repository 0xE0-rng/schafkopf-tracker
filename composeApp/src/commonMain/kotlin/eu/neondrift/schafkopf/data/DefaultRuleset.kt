package eu.neondrift.schafkopf.data

import eu.neondrift.schafkopf.domain.model.GameCategory
import eu.neondrift.schafkopf.domain.model.GameConfig
import eu.neondrift.schafkopf.domain.model.GameType
import eu.neondrift.schafkopf.domain.model.RamschContraType

object DefaultRuleset {

    val config = GameConfig(
        name = "Standard Bayerisch",
        isDefault = true,
        laufendeUnitPts = 10,
        schneiderBonusPts = 10,
        schwarzBonusPts = 10,
        kontraEnabled = true,
        reEnabled = true,
        ramschEnabled = true,
        ramschContraType = RamschContraType.NONE,
        ramschContraBonusPts = 0,
        ramschDurchmarschThreshold = 120,
        ramschJungfrauEnabled = false,
        ramschJungfrauStacks = false,
    )

    fun gameTypes(configId: Long): List<GameType> = listOf(
        GameType(
            configId = configId,
            name = "Sauspiel",
            category = GameCategory.SAUSPIEL,
            baseValuePts = 10,
            minLaufende = 3,
            isEnabled = true,
            sortOrder = 0,
        ),
        GameType(
            configId = configId,
            name = "Wenz",
            category = GameCategory.WENZ,
            baseValuePts = 50,
            minLaufende = 2,
            isEnabled = true,
            sortOrder = 1,
        ),
        GameType(
            configId = configId,
            name = "Geier",
            category = GameCategory.GEIER,
            baseValuePts = 50,
            minLaufende = 2,
            isEnabled = false,
            sortOrder = 2,
        ),
        GameType(
            configId = configId,
            name = "Farbsolo",
            category = GameCategory.SOLO,
            baseValuePts = 50,
            minLaufende = 3,
            isEnabled = true,
            sortOrder = 3,
        ),
        GameType(
            configId = configId,
            name = "Wenz Tout",
            category = GameCategory.WENZ,
            baseValuePts = 100,
            minLaufende = 2,
            isTout = true,
            isEnabled = true,
            sortOrder = 4,
        ),
        GameType(
            configId = configId,
            name = "Geier Tout",
            category = GameCategory.GEIER,
            baseValuePts = 100,
            minLaufende = 2,
            isTout = true,
            isEnabled = false,
            sortOrder = 5,
        ),
        GameType(
            configId = configId,
            name = "Solo Tout",
            category = GameCategory.SOLO,
            baseValuePts = 100,
            minLaufende = 3,
            isTout = true,
            isEnabled = true,
            sortOrder = 6,
        ),
        GameType(
            configId = configId,
            name = "Sie",
            category = GameCategory.SOLO,
            baseValuePts = 200,
            minLaufende = 0,
            isSie = true,
            isEnabled = true,
            sortOrder = 7,
        ),
        GameType(
            configId = configId,
            name = "Ramsch",
            category = GameCategory.RAMSCH,
            baseValuePts = 10,
            minLaufende = 0,
            isEnabled = true,
            sortOrder = 8,
        ),
    )
}
