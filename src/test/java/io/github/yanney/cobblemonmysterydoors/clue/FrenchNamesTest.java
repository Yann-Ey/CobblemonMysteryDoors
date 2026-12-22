package io.github.yanney.cobblemonmysterydoors.clue;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class FrenchNamesTest {
    @Test
    void accentsCaseAndPunctuationDoNotMatter() {
        assertEquals("evoli", FrenchNames.simplify(" ÉVOLI "));
        assertEquals("mmime", FrenchNames.simplify("M. Mime"));
        assertEquals("oeuf", FrenchNames.simplify("Œuf"));
        assertNotEquals(FrenchNames.simplify("Nidoran♀"), FrenchNames.simplify("Nidoran♂"));
    }

    @Test
    void theDescriptionHidesOnlyTheWholeName() {
        assertEquals("??? est l'ami de Mewtwo.", FrenchNames.mask("Mew est l'ami de Mewtwo.", "Mew"));
        assertEquals("Un ???.", FrenchNames.mask("Un évoli.", "Évoli"));
    }
}
