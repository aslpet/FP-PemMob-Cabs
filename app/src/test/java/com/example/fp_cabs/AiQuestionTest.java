package com.example.fp_cabs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.fp_cabs.data.remote.GeminiApiClient;
import com.example.fp_cabs.model.AiChatResponse;
import com.example.fp_cabs.model.AiQuestion;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class AiQuestionTest {

    @Test
    public void parsesQuestionsAndDropsQuickReplies() {
        String raw = "```json\n{\"replyText\":\"Oke!\",\"quickReplies\":[\"A\"],\"questions\":[" +
                "{\"header\":\"Budget\",\"question\":\"Budget-nya kira-kira?\",\"options\":[\"Hemat\",\"Sedang\",\"Bebas\"],\"multiSelect\":false}," +
                "{\"header\":\"Kuliner\",\"question\":\"Suka makanan apa?\",\"options\":[\"Pedas\",\"Manis\"],\"multiSelect\":true}" +
                "],\"readyToFinalize\":true}\n```";
        AiChatResponse r = GeminiApiClient.parseChatResponse(raw);
        assertEquals("Oke!", r.getReplyText());
        assertEquals(2, r.getQuestions().size());
        assertTrue(r.getQuickReplies().isEmpty());
        AiQuestion q = r.getQuestions().get(1);
        assertEquals("Kuliner", q.getHeader());
        assertTrue(q.isMultiSelect());
        assertEquals(Arrays.asList("Pedas", "Manis"), q.getOptions());
        assertTrue(r.isReadyToFinalize());
    }

    @Test
    public void responseWithoutQuestionsKeepsQuickReplies() {
        AiChatResponse r = GeminiApiClient.parseChatResponse("{\"replyText\":\"Hai\",\"quickReplies\":[\"A\",\"B\"]}");
        assertTrue(r.getQuestions().isEmpty());
        assertEquals(2, r.getQuickReplies().size());
    }

    @Test
    public void brokenQuestionsAreSkipped() {
        String raw = "{\"replyText\":\"x\",\"questions\":[" +
                "{\"question\":\"Satu opsi saja?\",\"options\":[\"Ya\"]}," +
                "{\"header\":\"Moda\",\"options\":[\"Motor\",\"Mobil\"]}," +
                "\"bukan objek\"," +
                "{\"header\":\"Transportasi umum\",\"question\":\"Naik apa?\",\"options\":[\"Motor\",\"motor\",\"Lainnya\",\" \",\"Mobil\"]}" +
                "]}";
        List<AiQuestion> qs = GeminiApiClient.parseChatResponse(raw).getQuestions();
        assertEquals(1, qs.size());
        // Opsi ganda (beda huruf besar), "Lainnya", dan kosong dibuang; header dipotong ke 14 huruf.
        assertEquals(Arrays.asList("Motor", "Mobil"), qs.get(0).getOptions());
        assertEquals("Transportasi u", qs.get(0).getHeader());
        assertFalse(qs.get(0).isMultiSelect());
    }

    @Test
    public void atMostThreeQuestionsAndFourOptions() {
        StringBuilder sb = new StringBuilder("{\"replyText\":\"x\",\"questions\":[");
        for (int i = 0; i < 5; i++) {
            if (i > 0) sb.append(',');
            sb.append("{\"header\":\"H").append(i).append("\",\"question\":\"Q?\",\"options\":[\"a\",\"b\",\"c\",\"d\",\"e\",\"f\"]}");
        }
        sb.append("]}");
        List<AiQuestion> qs = GeminiApiClient.parseChatResponse(sb.toString()).getQuestions();
        assertEquals(AiQuestion.MAX_QUESTIONS, qs.size());
        assertEquals(AiQuestion.MAX_OPTIONS, qs.get(0).getOptions().size());
    }

    @Test
    public void sanitizeRejectsEmptyQuestion() {
        assertNull(AiQuestion.sanitize("H", "  ", Arrays.asList("a", "b"), false));
        assertEquals("Pertanyaan", AiQuestion.sanitize(null, "Q?", Arrays.asList("a", "b"), false).getHeader());
    }

    @Test
    public void formatAnswersOneLinePerQuestion() {
        List<AiQuestion> qs = Arrays.asList(
                new AiQuestion("Budget", "?", Arrays.asList("Hemat", "Bebas"), false),
                new AiQuestion("Kuliner", "?", Arrays.asList("Pedas", "Manis"), true),
                new AiQuestion("Teman", "?", Arrays.asList("Sendiri", "Pasangan"), false)
        );
        String text = AiQuestion.formatAnswers(qs, Arrays.asList(
                Collections.singletonList("Hemat"),
                Arrays.asList("Pedas", "Manis"),
                null
        ));
        assertEquals("Budget: Hemat\nKuliner: Pedas, Manis\nTeman: terserah", text);
    }

    @Test
    public void allSkippedGivesFreeHandMessage() {
        List<AiQuestion> qs = Collections.singletonList(new AiQuestion("Budget", "?", Arrays.asList("a", "b"), false));
        assertEquals("Terserah kamu saja untuk detail-detail itu.",
                AiQuestion.formatAnswers(qs, Collections.singletonList(Collections.emptyList())));
    }
}
