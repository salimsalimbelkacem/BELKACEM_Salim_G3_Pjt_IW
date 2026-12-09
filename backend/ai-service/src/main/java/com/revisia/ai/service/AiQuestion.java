package com.revisia.ai.service;

import java.util.List;

public record AiQuestion(String prompt, String explanation, List<AiAnswer> answers) {
}
