package com.janne6565.roomie.services.ikea;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.model.core.IkeaModelDto;
import com.janne6565.roomie.model.exception.BadGatewayException;
import com.janne6565.roomie.model.exception.IkeaModelNotFoundException;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

    private static final String MODEL_API = "http://models.example";
    private static final String MODEL = MODEL_API + "/v1/models/39443054";

    private record Fixture(IkeaService service, MockRestServiceServer server) {}

    private static Fixture fixture(String token) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RoomieProperties properties = mock(RoomieProperties.class);
        when(properties.ikea()).thenReturn(new RoomieProperties.Ikea(
                "https://search.example", MODEL_API, token, "de", "de", "test-agent", 16));
        return new Fixture(new IkeaService(properties, builder.build(), mock(RoomieMetrics.class)), server);
    }

    @Test
    void modelInfo_measuresTheModelAndServesTheSameDownload() {
        Fixture f = fixture("secret");
        byte[] glb = TestGlb.box(new double[] {-0.9, 0, -0.4}, new double[] {0.9, 0.83, 0.4}, "");
        f.server().expect(ExpectedCount.once(), requestTo(MODEL))
                .andExpect(header("Authorization", "Bearer secret"))
                .andRespond(withSuccess(glb, MediaType.parseMediaType("model/gltf-binary")));

        IkeaModelDto info = f.service().modelInfo("s39443054");

        assertThat(info.widthCm()).isCloseTo(180, within(1e-6));
        assertThat(info.depthCm()).isCloseTo(80, within(1e-6));
        assertThat(info.heightCm()).isCloseTo(83, within(1e-6));
        assertThat(info.modelPath()).isEqualTo("/api/v1/ikea/products/s39443054/model.glb");
        // The browser's download right after is answered from the cache.
        assertThat(f.service().modelFile("s39443054")).isEqualTo(glb);
        f.server().verify();
    }

    @Test
    void modelInfo_isNotFoundAndCachedWhenThereIsNoModel() {
        Fixture f = fixture("secret");
        f.server().expect(ExpectedCount.once(), requestTo(MODEL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> f.service().modelInfo("39443054")).isInstanceOf(IkeaModelNotFoundException.class);
        assertThatThrownBy(() -> f.service().modelInfo("39443054")).isInstanceOf(IkeaModelNotFoundException.class);
        f.server().verify();
    }

    @Test
    void modelInfo_isBadGatewayAndUncachedWhenTheTokenIsRefused() {
        Fixture f = fixture("wrong");
        f.server().expect(ExpectedCount.twice(), requestTo(MODEL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> f.service().modelInfo("39443054")).isInstanceOf(BadGatewayException.class);
        assertThatThrownBy(() -> f.service().modelInfo("39443054")).isInstanceOf(BadGatewayException.class);
        f.server().verify();
    }

    @Test
    void modelInfo_isNotFoundWithoutCallingAnythingWhenNoTokenIsSet() {
        Fixture f = fixture("");

        assertThatThrownBy(() -> f.service().modelInfo("39443054")).isInstanceOf(IkeaModelNotFoundException.class);
        f.server().verify();
    }

    private static final String SEARCH = "https://search.example/de/de/search?c=sr&v=20210322";
    private static final String SEARCH_BODY = """
            {"results":[{"items":[
              {"product":{"itemNo":"90404799","name":"MALM","typeName":"Bettgestell"}},
              {"product":{"itemNo":"s39443054","name":"KIVIK","typeName":"Sofa"}},
              {"product":{"itemNo":"11111111","name":"LACK","typeName":"Tisch"}}]}]}
            """;

    private static String modelPage(int total, int offset, String... ids) {
        StringBuilder models = new StringBuilder();
        for (String id : ids) {
            models.append(models.isEmpty() ? "" : ",").append("{\"id\":\"").append(id).append("\"}");
        }
        return "{\"total\":" + total + ",\"offset\":" + offset + ",\"models\":[" + models + "]}";
    }

    @Test
    void search_flagsHitsWithAModel_fromThePagedIndex_loadedOnce() {
        Fixture f = fixture("secret");
        f.server().expect(ExpectedCount.once(), requestTo(SEARCH))
                .andRespond(withSuccess(SEARCH_BODY, MediaType.APPLICATION_JSON));
        f.server().expect(ExpectedCount.once(), requestTo(MODEL_API + "/v1/models?limit=5000&offset=0"))
                .andExpect(header("Authorization", "Bearer secret"))
                .andRespond(withSuccess(modelPage(2, 0, "90404799"), MediaType.APPLICATION_JSON));
        f.server().expect(ExpectedCount.once(), requestTo(MODEL_API + "/v1/models?limit=5000&offset=1"))
                .andRespond(withSuccess(modelPage(2, 1, "39443054"), MediaType.APPLICATION_JSON));

        var first = f.service().search("bett", 24);
        var again = f.service().search("bett", 24);

        assertThat(first).extracting(p -> p.hasModel()).containsExactly(true, true, false);
        assertThat(again).extracting(p -> p.hasModel()).containsExactly(true, true, false);
        f.server().verify();
    }

    @Test
    void search_leavesTheFlagUnknownWhenTheIndexFails() {
        Fixture f = fixture("secret");
        f.server().expect(ExpectedCount.once(), requestTo(SEARCH))
                .andRespond(withSuccess(SEARCH_BODY, MediaType.APPLICATION_JSON));
        f.server().expect(ExpectedCount.once(), requestTo(MODEL_API + "/v1/models?limit=5000&offset=0"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(f.service().search("bett", 24)).extracting(p -> p.hasModel()).containsOnlyNulls();
        f.server().verify();
    }

    @Test
    void search_leavesTheFlagUnknownWithoutAToken() {
        Fixture f = fixture("");
        f.server().expect(ExpectedCount.once(), requestTo(SEARCH))
                .andRespond(withSuccess(SEARCH_BODY, MediaType.APPLICATION_JSON));

        assertThat(f.service().search("bett", 24)).extracting(p -> p.hasModel()).containsOnlyNulls();
        f.server().verify();
    }
}
