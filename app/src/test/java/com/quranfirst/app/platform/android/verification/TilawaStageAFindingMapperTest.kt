package com.quranfirst.app.platform.android.verification

import com.quranfirst.app.domain.verification.StageAFindingCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TilawaStageAFindingMapperTest {
    @Test
    fun mapsOnlyStageAContentAndSequenceClasses() {
        assertEquals(
            StageAFindingCategory.POSSIBLE_SUBSTITUTION,
            TilawaStageAFindingMapper.category("wrong_word"),
        )
        assertEquals(
            StageAFindingCategory.POSSIBLE_OMISSION,
            TilawaStageAFindingMapper.category("omitted_word"),
        )
        assertEquals(
            StageAFindingCategory.POSSIBLE_OMISSION,
            TilawaStageAFindingMapper.category("skipped_passage"),
        )
        assertEquals(
            StageAFindingCategory.POSSIBLE_INSERTION,
            TilawaStageAFindingMapper.category("added_word"),
        )
    }

    @Test
    fun doesNotMapPronunciationOrUnknownClassesIntoStageA() {
        assertNull(TilawaStageAFindingMapper.category("makharij"))
        assertNull(TilawaStageAFindingMapper.category("madd_natural"))
        assertNull(TilawaStageAFindingMapper.category("future_unknown_class"))
    }
}
