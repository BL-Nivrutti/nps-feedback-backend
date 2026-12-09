package com.bridgelabz.nps_feedback_backend.util;

import com.bridgelabz.nps_feedback_backend.dto.QuestionCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Parses CSV uploads into {@link ParsedCsvRow} records for {@code QB-BE-07} bulk import.
 * Expected header columns: {@code code,text,type} plus optional
 * {@code nps,min,max,minLabel,maxLabel,options,gridRows,gridColumns}.
 */
@Component
public class QuestionCsvParser {

	public static final int MAX_CSV_ROWS = 500;

	public record ParsedCsvRow(int rowNumber, String rawCode, QuestionCreateRequest request, String parseError) {
	}

	public List<ParsedCsvRow> parse(InputStream inputStream) {
		List<String> lines = readNonBlankLines(inputStream);
		if (lines.isEmpty()) {
			throw new BusinessValidationException("CSV file is empty");
		}

		List<String> headers = parseCsvLine(lines.get(0));
		Map<String, Integer> headerIndex = buildHeaderIndex(headers);
		requireHeaders(headerIndex, "code", "text", "type");

		if (lines.size() - 1 > MAX_CSV_ROWS) {
			throw new BusinessValidationException("CSV exceeds maximum allowed rows (" + MAX_CSV_ROWS + ")");
		}
		if (lines.size() == 1) {
			throw new BusinessValidationException("CSV file contains headers only and no data rows");
		}

		List<ParsedCsvRow> rows = new ArrayList<>();
		for (int i = 1; i < lines.size(); i++) {
			int rowNumber = i + 1; // 1-based physical line number (header is row 1)
			rows.add(parseDataRow(rowNumber, lines.get(i), headerIndex));
		}
		return rows;
	}

	private ParsedCsvRow parseDataRow(int rowNumber, String line, Map<String, Integer> headerIndex) {
		List<String> cols;
		try {
			cols = parseCsvLine(line);
		} catch (IllegalArgumentException ex) {
			return new ParsedCsvRow(rowNumber, null, null, ex.getMessage());
		}

		String code = cell(cols, headerIndex, "code");
		String text = cell(cols, headerIndex, "text");
		String rawType = cell(cols, headerIndex, "type");

		if (rawType == null || rawType.isBlank()) {
			return new ParsedCsvRow(rowNumber, code, null, "Question type is required");
		}
		QuestionType type;
		try {
			type = QuestionType.valueOf(rawType.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException ex) {
			return new ParsedCsvRow(rowNumber, code, null, "Unknown question type: " + rawType.trim());
		}

		Boolean nps;
		try {
			nps = parseOptionalBoolean(cell(cols, headerIndex, "nps"));
		} catch (IllegalArgumentException ex) {
			return new ParsedCsvRow(rowNumber, code, null, ex.getMessage());
		}

		ScaleConfigDto config;
		try {
			config = buildScaleConfig(cols, headerIndex);
		} catch (IllegalArgumentException ex) {
			return new ParsedCsvRow(rowNumber, code, null, ex.getMessage());
		}

		List<QuestionOptionDto> options = buildOptions(cols, headerIndex);
		QuestionCreateRequest request = new QuestionCreateRequest(code, text, type, config, nps, options);
		return new ParsedCsvRow(rowNumber, code, request, null);
	}

	private ScaleConfigDto buildScaleConfig(List<String> cols, Map<String, Integer> headerIndex) {
		Integer min = parseOptionalInteger(cell(cols, headerIndex, "min"), "min");
		Integer max = parseOptionalInteger(cell(cols, headerIndex, "max"), "max");
		String minLabel = cell(cols, headerIndex, "minlabel");
		String maxLabel = cell(cols, headerIndex, "maxlabel");
		if (min == null && max == null && isBlank(minLabel) && isBlank(maxLabel)) {
			return null;
		}
		return new ScaleConfigDto(min, max, minLabel, maxLabel);
	}

	private List<QuestionOptionDto> buildOptions(List<String> cols, Map<String, Integer> headerIndex) {
		List<QuestionOptionDto> result = new ArrayList<>();
		appendPipeOptions(result, cell(cols, headerIndex, "options"), OptionRole.CHOICE);
		appendPipeOptions(result, cell(cols, headerIndex, "gridrows"), OptionRole.GRID_ROW);
		appendPipeOptions(result, cell(cols, headerIndex, "gridcolumns"), OptionRole.GRID_COLUMN);
		return result;
	}

	private void appendPipeOptions(List<QuestionOptionDto> target, String raw, OptionRole role) {
		if (isBlank(raw)) {
			return;
		}
		int order = 1;
		for (String part : raw.split("\\|")) {
			String label = part.trim();
			if (!label.isEmpty()) {
				target.add(new QuestionOptionDto(null, label, null, role, order++));
			}
		}
	}

	private List<String> readNonBlankLines(InputStream inputStream) {
		List<String> lines = new ArrayList<>();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
			String line;
			boolean first = true;
			while ((line = reader.readLine()) != null) {
				if (first) {
					line = stripUtf8Bom(line);
					first = false;
				}
				if (!line.isBlank()) {
					lines.add(line);
				}
			}
		} catch (IOException ex) {
			throw new BusinessValidationException("Failed to read CSV file");
		}
		return lines;
	}

	private String stripUtf8Bom(String line) {
		return line.startsWith("\uFEFF") ? line.substring(1) : line;
	}

	private Map<String, Integer> buildHeaderIndex(List<String> headers) {
		Map<String, Integer> map = new HashMap<>();
		for (int i = 0; i < headers.size(); i++) {
			String key = headers.get(i).trim().toLowerCase(Locale.ROOT);
			if (!key.isEmpty()) {
				map.putIfAbsent(key, i);
			}
		}
		return map;
	}

	private void requireHeaders(Map<String, Integer> headerIndex, String... required) {
		List<String> missing = new ArrayList<>();
		for (String req : required) {
			if (!headerIndex.containsKey(req)) {
				missing.add(req);
			}
		}
		if (!missing.isEmpty()) {
			throw new BusinessValidationException("Missing required CSV header(s): " + String.join(", ", missing));
		}
	}

	private String cell(List<String> cols, Map<String, Integer> headerIndex, String name) {
		Integer idx = headerIndex.get(name);
		if (idx == null || idx >= cols.size()) {
			return null;
		}
		String val = cols.get(idx).trim();
		return val.isEmpty() ? null : val;
	}

	private Boolean parseOptionalBoolean(String raw) {
		if (isBlank(raw)) {
			return Boolean.FALSE;
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		if ("true".equals(normalized) || "1".equals(normalized) || "yes".equals(normalized)) {
			return Boolean.TRUE;
		}
		if ("false".equals(normalized) || "0".equals(normalized) || "no".equals(normalized)) {
			return Boolean.FALSE;
		}
		throw new IllegalArgumentException("Invalid boolean for nps: " + raw);
	}

	private Integer parseOptionalInteger(String raw, String fieldName) {
		if (isBlank(raw)) {
			return null;
		}
		try {
			return Integer.valueOf(raw.trim());
		} catch (NumberFormatException ex) {
			throw new IllegalArgumentException("Invalid integer for " + fieldName + ": " + raw);
		}
	}

	private boolean isBlank(String val) {
		return val == null || val.isBlank();
	}

	/**
	 * Parses a single RFC-4180 CSV line supporting quoted fields and escaped quotes ({@code ""}).
	 */
	List<String> parseCsvLine(String line) {
		List<String> cells = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		boolean inQuotes = false;

		for (int i = 0; i < line.length(); i++) {
			char c = line.charAt(i);
			if (inQuotes) {
				if (c == '"') {
					if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
						current.append('"');
						i++;
					} else {
						inQuotes = false;
					}
				} else {
					current.append(c);
				}
			} else if (c == '"') {
				if (current.length() > 0) {
					throw new IllegalArgumentException("Unexpected quote inside unquoted CSV field");
				}
				inQuotes = true;
			} else if (c == ',') {
				cells.add(current.toString());
				current.setLength(0);
			} else {
				current.append(c);
			}
		}
		if (inQuotes) {
			throw new IllegalArgumentException("Unclosed quoted field in CSV row");
		}
		cells.add(current.toString());
		return cells;
	}
}
