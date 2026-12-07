package com.janne6565.roomie.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.janne6565.roomie.model.action.SaveApartmentAction;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Bodies copied from what the client sends: binding problems never show in unit tests otherwise. */
class RequestBindingTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void saveApartment_bindsFirstWriteWithoutBaseRevision() {
        SaveApartmentAction action = mapper.readValue("""
                {"name":"Kastanienallee 12","icon":"house","roomHeight":2.5,"areaSquareMetres":73.4,"roomCount":4,
                 "document":{"version":1,"walls":[{"id":"w1","a":"c1","b":"c2","thickness":0.24}]},
                 "clientUpdatedAt":"2026-12-07T10:15:30.123Z"}""", SaveApartmentAction.class);

        assertThat(action.baseRevision()).isNull();
        assertThat(action.document()).containsKey("walls");
        assertThat(action.roomHeight()).isEqualTo(2.5);
    }
}
