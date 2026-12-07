package com.janne6565.roomie.services.ikea;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.janne6565.roomie.model.exception.IkeaModelNotFoundException;
import org.junit.jupiter.api.Test;

class IkeaServiceTest {

    @Test
    void normaliseItemNo_acceptsDottedAndCombinationNumbers() {
        assertThat(IkeaService.normaliseItemNo("804.889.64")).isEqualTo("80488964");
        assertThat(IkeaService.normaliseItemNo("S39443054")).isEqualTo("s39443054");
    }

    @Test
    void normaliseItemNo_rejectsAnythingThatCouldEscapeThePath() {
        assertThatThrownBy(() -> IkeaService.normaliseItemNo("../../admin")).isInstanceOf(IkeaModelNotFoundException.class);
        assertThatThrownBy(() -> IkeaService.normaliseItemNo("1234")).isInstanceOf(IkeaModelNotFoundException.class);
    }
}
