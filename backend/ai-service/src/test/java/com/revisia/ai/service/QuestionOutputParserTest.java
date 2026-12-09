package com.revisia.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.revisia.ai.exception.AiOutputException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionOutputParserTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private QuestionOutputParser parser;

    @BeforeEach
    void setUp() {
        parser = new QuestionOutputParser(objectMapper, new QuestionOutputValidator());
    }

    @Test
    void parsesAndNormalizesValidJson() {
        String content = json(5, 2, false);

        List<AiQuestion> questions = parser.parse(content, 5);

        assertThat(questions).hasSize(5);
        assertThat(questions.get(0).answers()).hasSize(2);
        assertThat(questions.get(0).answers().get(0).position()).isZero();
        assertThat(questions.get(0).answers().get(1).position()).isEqualTo(1);
        assertThat(questions.get(0).answers()).filteredOn(AiAnswer::correct).hasSize(1);
    }

    @Test
    void parsesJsonInsideMarkdownFence() {
        String content = "```json\n" + json(5, 2, false) + "\n```";

        List<AiQuestion> questions = parser.parse(content, 5);

        assertThat(questions).hasSize(5);
    }

    @Test
    void rejectsWrongQuestionCount() {
        assertThatThrownBy(() -> parser.parse(json(4, 2, false), 5))
                .isInstanceOf(AiOutputException.class);
    }

    @Test
    void rejectsDuplicateAnswers() {
        assertThatThrownBy(() -> parser.parse(json(5, 2, true), 5))
                .isInstanceOf(AiOutputException.class);
    }

    @Test
    void rejectsMultipleCorrectAnswers() {
        assertThatThrownBy(() -> parser.parse(json(5, 2, false, true), 5))
                .isInstanceOf(AiOutputException.class);
    }

    @Test
    void rejectsInvalidJson() {
        assertThatThrownBy(() -> parser.parse("not json", 5))
                .isInstanceOf(AiOutputException.class);
    }

    private String json(int questions, int answers, boolean duplicate) {
        return json(questions, answers, duplicate, false);
    }

    private String json(int questions, int answers, boolean duplicate, boolean multipleCorrect) {
        ObjectNode root = objectMapper.createObjectNode();
        ArrayNode questionArray = root.putArray("questions");
        for (int questionIndex = 0; questionIndex < questions; questionIndex++) {
            ObjectNode question = questionArray.addObject();
            question.put("prompt", "Question " + questionIndex);
            question.put("explanation", "Explanation " + questionIndex);
            ArrayNode answerArray = question.putArray("answers");
            for (int answerIndex = 0; answerIndex < answers; answerIndex++) {
                ObjectNode answer = answerArray.addObject();
                String text = "Answer " + questionIndex + "-" + (duplicate ? 0 : answerIndex);
                answer.put("text", text);
                answer.put(
                        "correct",
                        answerIndex == 0 || (multipleCorrect && answerIndex == 1)
                );
                answer.put("position", answerIndex);
            }
        }
        return root.toString();
    }
}
