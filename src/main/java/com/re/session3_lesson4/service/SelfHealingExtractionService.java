package com.re.session3_lesson4.service;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;

@Service
public class SelfHealingExtractionService {

    private final ChatModel chatModel;

    public SelfHealingExtractionService(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    // Default record dùng làm fallback
    public record CandidateResult(
            String name,
            String email,
            String phone,
            String skills
    ) {
        public static CandidateResult defaultResult() {
            return new CandidateResult(
                    "Unknown",
                    "Unknown",
                    "Unknown",
                    "Unknown"
            );
        }
    }

    public CandidateResult extractWithRetry(String rawText, int maxRetries) {

        BeanOutputConverter<CandidateResult> converter =
                new BeanOutputConverter<>(CandidateResult.class);

        String formatInstruction = converter.getFormat();

        String prompt = """
                Extract candidate information from the following resume.

                Resume:
                %s

                Return the result strictly according to this format:
                %s
                """.formatted(rawText, formatInstruction);

        // Tổng số lần gọi AI = lần đầu + maxRetries
        for (int attempt = 0; attempt <= maxRetries; attempt++) {

            try {

                // Gọi AI
                String response = chatModel.call(prompt);

                // Convert JSON AI trả về thành Java object
                return converter.convert(response);

            } catch (Exception ex) {

                String errorMessage = ex.getMessage();

                System.out.println(
                        "AI extraction failed. Attempt "
                                + (attempt + 1)
                                + "/"
                                + (maxRetries + 1)
                );

                // Nếu đã hết số lần retry -> fallback
                if (attempt == maxRetries) {
                    System.out.println(
                            "Maximum retry attempts reached. Returning default result."
                    );

                    return CandidateResult.defaultResult();
                }

                /*
                 * Error Feedback Loop:
                 * Gửi lỗi Jackson/JSON quay lại cho AI
                 * để AI tự sửa kết quả ở lần tiếp theo.
                 */
                prompt = """
                        Your previous response could not be parsed.

                        The parser returned the following error:
                        %s

                        Please carefully fix the JSON structure and return
                        ONLY valid JSON.

                        Follow this exact format:
                        %s

                        Original resume:
                        %s

                        Do not include Markdown code fences.
                        Do not include explanations.
                        Return only the corrected JSON.
                        """.formatted(
                        errorMessage,
                        formatInstruction,
                        rawText
                );
            }
        }

        // Trường hợp dự phòng
        return CandidateResult.defaultResult();
    }
}