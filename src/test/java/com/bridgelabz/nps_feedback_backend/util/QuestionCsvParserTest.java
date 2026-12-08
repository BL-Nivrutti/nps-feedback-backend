package com.bridgelabz.nps_feedback_backend.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import com.bridgelabz.nps_feedback_backend.util.QuestionCsvParser.ParsedCsvRow;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuestionCsvParserTest {

	private final QuestionCsvParser parser = new QuestionCsvParser();

	@Test
	void parsesQuotedFieldsScaleAndGridColumns() {
		String csv = "\uFEFF"
			+ "code,text,type,nps,min,max,minLabel,maxLabel,options,gridRows,gridColumns\n"
			+ "Q_EMAIL,Email,EMAIL,,,,,,,,\n"
			+ "Q2_RECOMMEND,\"How likely, overall, are you to recommend?\",LINEAR_SCALE,true,0,10,Definitely will not,Definitely will,,,\n"
			+ "Q_PACE,Pace?,MCQ,,,,,,Too slow|Just right|Too fast,,\n"
			+ "Q_COVERAGE,Checklist,GRID,,,,,,,Practice review|Concept session,Yes|No\n";

		List<ParsedCsvRow> rows = parser.parse(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));

		assertThat(rows).hasSize(4);
		assertThat(rows.get(0).rowNumber()).isEqualTo(2);
		assertThat(rows.get(1).request().text()).isEqualTo("How likely, overall, are you to recommend?");
		assertThat(rows.get(1).request().nps()).isTrue();
		assertThat(rows.get(1).request().config().max()).isEqualTo(10);
		assertThat(rows.get(2).request().options()).hasSize(3);
		assertThat(rows.get(3).request().type()).isEqualTo(QuestionType.GRID);
		assertThat(rows.get(3).request().options())
			.filteredOn(o -> o.optionRole() == OptionRole.GRID_ROW)
			.hasSize(2);
		assertThat(rows.get(3).request().options())
			.filteredOn(o -> o.optionRole() == OptionRole.GRID_COLUMN)
			.hasSize(2);
	}

	@Test
	void capturesRowLevelParseErrorsWithoutStoppingBatch() {
		String csv = ""
			+ "code,text,type,min\n"
			+ "Q_BAD,Some text,UNKNOWN_TYPE,\n"
			+ "Q_NUM,Rate,LINEAR_SCALE,not_a_number\n"
			+ "Q_OK,Valid email,EMAIL,\n";

		List<ParsedCsvRow> rows = parser.parse(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));

		assertThat(rows).hasSize(3);
		assertThat(rows.get(0).parseError()).contains("Unknown question type");
		assertThat(rows.get(1).parseError()).contains("Invalid integer");
		assertThat(rows.get(2).parseError()).isNull();
	}

	@Test
	void rejectsMissingHeadersOrEmptyFile() {
		assertThatThrownBy(() -> parser.parse(new ByteArrayInputStream(new byte[0])))
			.isInstanceOf(BusinessValidationException.class);

		String missingType = "code,text\nQ_1,Hello\n";
		assertThatThrownBy(() -> parser.parse(new ByteArrayInputStream(missingType.getBytes(StandardCharsets.UTF_8))))
			.isInstanceOf(BusinessValidationException.class);
	}
}
