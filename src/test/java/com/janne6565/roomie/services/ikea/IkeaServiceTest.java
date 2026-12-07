package com.janne6565.roomie.services.ikea;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.model.exception.BadGatewayException;
import com.janne6565.roomie.model.exception.IkeaModelNotFoundException;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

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

    private static final String MODEL_API = "https://models.example";
    private static final String LOOKUP = MODEL_API + "/de/de/rotera/data/model/39443054/";

    private record Fixture(IkeaService service, MockRestServiceServer server) {}

    private static Fixture fixture() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RoomieProperties properties = mock(RoomieProperties.class);
        when(properties.ikea()).thenReturn(new RoomieProperties.Ikea(
                "https://search.example", MODEL_API, "client", "de", "de", "test-agent", 16));
        return new Fixture(new IkeaService(properties, builder.build(), mock(RoomieMetrics.class)), server);
    }

    @Test
    void modelInfo_isNotFoundWhenIkeaHasNoModel() {
        Fixture f = fixture();
        f.server().expect(ExpectedCount.once(), requestTo(LOOKUP)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> f.service().modelInfo("39443054")).isInstanceOf(IkeaModelNotFoundException.class);
        // Cached: a second ask does not reach IKEA again.
        assertThatThrownBy(() -> f.service().modelInfo("39443054")).isInstanceOf(IkeaModelNotFoundException.class);
        f.server().verify();
    }

    @Test
    void modelInfo_isBadGatewayAndUncachedWhenIkeaRefuses() {
        Fixture f = fixture();
        f.server().expect(ExpectedCount.twice(), requestTo(LOOKUP)).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> f.service().modelInfo("39443054")).isInstanceOf(BadGatewayException.class);
        assertThatThrownBy(() -> f.service().modelInfo("39443054")).isInstanceOf(BadGatewayException.class);
        f.server().verify();
    }
}
