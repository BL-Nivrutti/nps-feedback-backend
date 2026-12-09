package com.bridgelabz.nps_feedback_backend.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Serializes {@link QuestionConfig} to and from MySQL JSON strings.
 */
@Converter
public class QuestionConfigConverter implements AttributeConverter<QuestionConfig, String> {

	private static final ObjectMapper OBJECT_MAPPER = JsonMapper.builder().build();

	@Override
	public String convertToDatabaseColumn(QuestionConfig attribute) {
		if (attribute == null) {
			return null;
		}
		try {
			return OBJECT_MAPPER.writeValueAsString(attribute);
		} catch (JacksonException ex) {
			throw new IllegalArgumentException("Failed to serialize QuestionConfig to JSON", ex);
		}
	}

	@Override
	public QuestionConfig convertToEntityAttribute(String dbData) {
		if (dbData == null || dbData.isBlank()) {
			return null;
		}
		try {
			return OBJECT_MAPPER.readValue(dbData, QuestionConfig.class);
		} catch (JacksonException ex) {
			throw new IllegalArgumentException("Failed to deserialize QuestionConfig from JSON", ex);
		}
	}
}
