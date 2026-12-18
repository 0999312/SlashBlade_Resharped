package mods.flammpfeil.slashblade.event.handler;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RefineHandlerDamageTest {
    @Test
    void refinementDeductsRepairAmountWithoutGoingNegative() {
        assertEquals(70, RefineHandler.damageAfterRefinement(100, 10, 6));
        assertEquals(0, RefineHandler.damageAfterRefinement(5, 10, 6));
        assertEquals(0, RefineHandler.damageAfterRefinement(0, 10, 6));
    }

    @Test
    void repairAmountScalesWithMaterialCostAndLevel() {
        assertEquals(90, RefineHandler.damageAfterRefinement(100, 10, 0));
        assertEquals(99, RefineHandler.damageAfterRefinement(100, 1, 1));
        assertEquals(98, RefineHandler.damageAfterRefinement(100, 1, 4));
        assertEquals(100, RefineHandler.damageAfterRefinement(100, 0, 4));
    }
}
