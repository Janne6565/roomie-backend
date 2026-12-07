package com.janne6565.roomie.services.polypizza;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.model.core.PolyPizzaModelDto;
import com.janne6565.roomie.model.core.PolyPizzaSearchDto;
import com.janne6565.roomie.model.exception.BadGatewayException;
import com.janne6565.roomie.model.exception.PolyPizzaDisabledException;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PolyPizzaServiceTest {

    private static final String API = "https://api.example/v1.1";
    private static final String SOFA_PAGE_0 = API + "/search/sofa?Category=4&Limit=32&Page=0";

    /** Shaped like a real answer: PascalCase keys, "Tri Count" with a space, "Licence". */
    private static final String RESPONSE = """
            {"total": 40, "results": [
              {"ID": "cc0", "Title": "Sofa", "Attribution": null,
               "Thumbnail": "https://static.poly.pizza/a.webp", "Download": "https://static.poly.pizza/a.glb",
               "Tri Count": 900, "Creator": {"Username": "Quaternius"}, "Tags": ["sofa"],
               "Licence": "CC0 1.0", "Animated": false},
              {"ID": "by", "Title": "Couch", "Attribution": "\\"Couch\\" by CMHT Oculus, https://poly.pizza/m/by.",
               "Thumbnail": "https://static.poly.pizza/b.webp", "Download": "https://static.poly.pizza/b.glb",
               "Tri Count": 4078, "Creator": {"Username": "CMHT Oculus"}, "Tags": ["sofa", "lounge"],
               "Licence": "CC-BY 3.0", "Animated": false},
              {"ID": "nd", "Title": "Locked", "Download": "https://static.poly.pizza/c.glb",
               "Creator": {"Username": "x"}, "Licence": "CC-BY-ND 4.0", "Animated": false},
              {"ID": "anim", "Title": "Rocking", "Download": "https://static.poly.pizza/d.glb",
               "Creator": {"Username": "x"}, "Licence": "CC0 1.0", "Animated": true},
              {"ID": "evil", "Title": "Elsewhere", "Download": "https://evil.example/e.glb",
               "Creator": {"Username": "x"}, "Licence": "CC0 1.0", "Animated": false}
            ]}
            """;

    private record Fixture(PolyPizzaService service, MockRestServiceServer server) {}

    private static Fixture fixture(String apiKey) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RoomieProperties properties = mock(RoomieProperties.class);
        when(properties.polyPizza()).thenReturn(new RoomieProperties.PolyPizza(API, apiKey, "static.poly.pizza"));
        return new Fixture(new PolyPizzaService(properties, builder.build(), mock(RoomieMetrics.class)), server);
    }

    @Test
    void search_keepsOnlyStillFreeModelsOnTheCdnAndCaches() {
        Fixture f = fixture("secret");
        f.server().expect(ExpectedCount.once(), requestTo(SOFA_PAGE_0))
                .andExpect(header("x-auth-token", "secret"))
                .andRespond(withSuccess(RESPONSE, MediaType.APPLICATION_JSON));

        PolyPizzaSearchDto result = f.service().search(" Sofa ", 0);
        f.service().search("sofa", 0);

        assertThat(result.results()).extracting(PolyPizzaModelDto::id).containsExactly("cc0", "by");
        assertThat(result.total()).isEqualTo(40);
        assertThat(result.hasMore()).isTrue();
        PolyPizzaModelDto byModel = result.results().get(1);
        assertThat(byModel.licence()).isEqualTo("CC-BY");
        assertThat(byModel.creator()).isEqualTo("CMHT Oculus");
        assertThat(byModel.attribution()).startsWith("\"Couch\" by CMHT Oculus");
        assertThat(byModel.pageUrl()).isEqualTo("https://poly.pizza/m/by");
        assertThat(byModel.triCount()).isEqualTo(4078);
        // Poly Pizza gave no attribution for the CC0 one: a credit is still worded for it.
        assertThat(result.results().get(0).attribution()).isEqualTo("\"Sofa\" by Quaternius, https://poly.pizza/m/cc0");
        f.server().verify();
    }

    @Test
    void search_isUnavailableWithoutAKey() {
        Fixture f = fixture("");
        assertThatThrownBy(() -> f.service().search("sofa", 0)).isInstanceOf(PolyPizzaDisabledException.class);
    }

    @Test
    void search_isBadGatewayAndUncachedWhenPolyPizzaFails() {
        Fixture f = fixture("secret");
        f.server().expect(ExpectedCount.twice(), requestTo(SOFA_PAGE_0)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> f.service().search("sofa", 0)).isInstanceOf(BadGatewayException.class);
        assertThatThrownBy(() -> f.service().search("sofa", 0)).isInstanceOf(BadGatewayException.class);
        f.server().verify();
    }

    @Test
    void licence_mapsOnlyCc0AndPlainCcBy() {
        assertThat(PolyPizzaService.licence("CC0 1.0")).isEqualTo("CC0");
        assertThat(PolyPizzaService.licence("CC-BY 3.0")).isEqualTo("CC-BY");
        assertThat(PolyPizzaService.licence("CC-BY-SA 4.0")).isNull();
        assertThat(PolyPizzaService.licence("CC-BY-NC 4.0")).isNull();
        assertThat(PolyPizzaService.licence(null)).isNull();
    }
}
