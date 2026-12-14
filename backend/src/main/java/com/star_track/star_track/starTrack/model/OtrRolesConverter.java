package com.star_track.star_track.starTrack.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

@Converter
public class OtrRolesConverter implements AttributeConverter<List<String>, String> {
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    @Override public String convertToDatabaseColumn(List<String> value) {
        return value == null ? null : MAPPER.writeValueAsString(value);
    }

    @Override public List<String> convertToEntityAttribute(String value) {
        return value == null ? null : new ArrayList<>(Arrays.asList(MAPPER.readValue(value, String[].class)));
    }
}
