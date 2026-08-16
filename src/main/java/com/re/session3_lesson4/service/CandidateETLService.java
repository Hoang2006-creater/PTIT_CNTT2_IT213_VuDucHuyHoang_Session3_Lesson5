package com.re.session3_lesson4.service;

import com.re.session3_lesson4.entity.Candidate;
import com.re.session3_lesson4.record.CandidateExtraction;
import com.re.session3_lesson4.repository.CandidateRepository;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

@Service
public class CandidateETLService {

    private final ChatModel chatModel;
    private final CandidateRepository candidateRepository;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$");

    public CandidateETLService(
            ChatModel chatModel,
            CandidateRepository candidateRepository
    ) {
        this.chatModel = chatModel;
        this.candidateRepository = candidateRepository;
    }

    @Transactional
    public Candidate processResume(String resumeText) {

        // =========================
        // EXTRACT
        // =========================

        BeanOutputConverter<CandidateExtraction> converter =
                new BeanOutputConverter<>(CandidateExtraction.class);

        String promptText = """
                Bạn là hệ thống HR chuyên phân tích CV ứng viên.

                Hãy đọc CV dưới đây và trích xuất:
                - fullName: họ tên ứng viên
                - phone: số điện thoại
                - email: email
                - skills: danh sách kỹ năng
                - yearsExperience: số năm kinh nghiệm

                Chỉ trả về JSON đúng theo format được yêu cầu.
                Không thêm Markdown hoặc lời giải thích.

                CV:
                %s

                Format:
                %s
                """.formatted(
                resumeText,
                converter.getFormat()
        );

        String rawResponse = chatModel.call(new Prompt(promptText))
                .getResult()
                .getOutput()
                .getText();

        if (rawResponse != null) {
            rawResponse = rawResponse.replaceAll("(?s)```json\\s*", "")
                    .replaceAll("(?s)```\\s*", "")
                    .trim();
        }

        CandidateExtraction extraction = converter.convert(rawResponse);

        // =========================
        // TRANSFORM / VALIDATION
        // =========================

        validate(extraction);

        // Kiểm tra email đã tồn tại
        if (candidateRepository.existsByEmail(extraction.email().trim())) {
            throw new IllegalArgumentException(
                    "Email ứng viên đã tồn tại: " + extraction.email().trim()
            );
        }

        Candidate candidate = new Candidate(
                extraction.fullName().trim(),
                extraction.phone() != null ? extraction.phone().trim() : "",
                extraction.email().trim(),
                extraction.skills() != null ? extraction.skills() : java.util.Collections.emptyList(),
                extraction.yearsExperience()
        );

        // =========================
        // LOAD
        // =========================

        return candidateRepository.save(candidate);
    }

    private void validate(CandidateExtraction extraction) {
        if (extraction == null) {
            throw new IllegalArgumentException(
                    "Không thể trích xuất thông tin từ CV"
            );
        }

        // Validation 1: Họ tên không được trống
        if (extraction.fullName() == null
                || extraction.fullName().isBlank()) {

            throw new IllegalArgumentException(
                    "Họ tên ứng viên không được để trống"
            );
        }

        // Validation 2: Email phải đúng định dạng
        if (extraction.email() == null
                || !EMAIL_PATTERN.matcher(extraction.email().trim()).matches()) {

            throw new IllegalArgumentException(
                    "Email ứng viên không hợp lệ"
            );
        }

        // Validation 3: Số năm kinh nghiệm >= 0
        if (extraction.yearsExperience() < 0) {

            throw new IllegalArgumentException(
                    "Số năm kinh nghiệm không được nhỏ hơn 0"
            );
        }
    }
}