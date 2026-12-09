package com.bridgelabz.nps_feedback_backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bridgelabz.nps_feedback_backend.entity.DefaultQuestion;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.repository.DefaultQuestionRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class DefaultQuestionSeederTest {

	@Mock
	private DefaultQuestionRepository defaultQuestionRepository;

	@Captor
	private ArgumentCaptor<List<DefaultQuestion>> savedCaptor;

	@Test
	void seedsEmailAndNpsDefaultQuestionsWhenTableIsEmpty() {
		when(defaultQuestionRepository.count()).thenReturn(0L);

		DefaultQuestionSeeder seeder = new DefaultQuestionSeeder(defaultQuestionRepository);
		seeder.run();

		verify(defaultQuestionRepository).saveAll(savedCaptor.capture());
		List<DefaultQuestion> seeded = savedCaptor.getValue();
		assertThat(seeded).hasSize(2);
		assertThat(seeded.get(0).getCode()).isEqualTo("Q_EMAIL");
		assertThat(seeded.get(0).getType()).isEqualTo(QuestionType.EMAIL);
		assertThat(seeded.get(0).isNps()).isFalse();
		assertThat(seeded.get(1).getCode()).isEqualTo("Q_RECOMMEND");
		assertThat(seeded.get(1).getType()).isEqualTo(QuestionType.LINEAR_SCALE);
		assertThat(seeded.get(1).isNps()).isTrue();
		assertThat(seeded.get(1).getConfig().getMin()).isEqualTo(0);
		assertThat(seeded.get(1).getConfig().getMax()).isEqualTo(10);
	}

	@Test
	void skipsSeedWhenDefaultQuestionsAlreadyExist() {
		when(defaultQuestionRepository.count()).thenReturn(2L);

		DefaultQuestionSeeder seeder = new DefaultQuestionSeeder(defaultQuestionRepository);
		seeder.run();

		verify(defaultQuestionRepository, never()).saveAll(anyList());
	}

	@Test
	void handlesConcurrentInsertGracefully() {
		when(defaultQuestionRepository.count()).thenReturn(0L);
		doThrow(new DataIntegrityViolationException("Duplicate")).when(defaultQuestionRepository).saveAll(anyList());

		DefaultQuestionSeeder seeder = new DefaultQuestionSeeder(defaultQuestionRepository);
		seeder.run();

		verify(defaultQuestionRepository).saveAll(anyList());
	}
}
