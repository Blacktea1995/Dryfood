package com.evomap.dryfood.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Khoa danh sach ly do huy don giua backend va giao dien.
 *
 * <p>Backend so khop CHUOI ly do; giao dien gui len dung chuoi do. Neu ai sua mot
 * ben — doi dau, doi tu — khach se bam "Xac nhan huy" va nhan 400, trong khi khong
 * co gi bao loi luc build. Test nay doc file giao dien va so tung dong.
 *
 * <p>Doc file nguon trong test la cach duy nhat o day: khong co hop dong API nao
 * mang danh sach nay, va mot test chi kiem tra backend se khong bao gio bao lech.
 */
class CancelReasonContractTest {

    /** Duong dan tu thu muc backend/ (noi maven chay test). */
    private static final Path FRONTEND_MODAL =
            Path.of("..", "frontend", "src", "store", "CancelOrderModal.jsx");

    private static List<String> reasonsFromFrontend() throws IOException {
        String src = Files.readString(FRONTEND_MODAL, StandardCharsets.UTF_8);

        // Lay khoi REASONS = [ ... ]; roi boc tung chuoi trong dau nhay don.
        Matcher block = Pattern.compile("const REASONS = \\[(.*?)\\];", Pattern.DOTALL).matcher(src);
        assertTrue(block.find(), "khong tim thay mang REASONS trong CancelOrderModal.jsx");

        String body = block.group(1);
        Matcher item = Pattern.compile("'([^']+)'").matcher(body);
        List<String> out = new java.util.ArrayList<>();
        while (item.find()) {
            out.add(item.group(1));
        }
        return out;
    }

    @Test
    @DisplayName("Danh sách lý do ở giao diện trùng khớp từng chữ với backend")
    void reasonsMatchBackend() throws IOException {
        List<String> fe = reasonsFromFrontend();
        List<String> be = OrderCancellationService.CUSTOMER_REASONS;

        assertEquals(be.size(), fe.size() - 1,
                "giao dien phai co dung " + be.size() + " ly do co san (them 'Lý do khác')");
        for (int i = 0; i < be.size(); i++) {
            assertEquals(be.get(i), fe.get(i),
                    "ly do thu " + (i + 1) + " lech giua backend va giao dien");
        }
    }

    @Test
    @DisplayName("Mục cuối ở giao diện đúng là nhãn 'Lý do khác' của backend")
    void lastOptionIsOtherReason() throws IOException {
        List<String> fe = reasonsFromFrontend();
        assertEquals(OrderCancellationService.REASON_OTHER, fe.get(fe.size() - 1));
    }

    @Test
    @DisplayName("Danh sách lý do không có mục trùng và không rỗng")
    void reasonsAreSane() {
        List<String> be = OrderCancellationService.CUSTOMER_REASONS;
        assertFalse(be.isEmpty());
        assertEquals(be.size(), be.stream().distinct().count(), "khong duoc co ly do trung");
        assertTrue(be.stream().noneMatch(String::isBlank));
    }

    @Test
    @DisplayName("Giới hạn ký tự ghi chú mà giao diện hiển thị khớp backend")
    void noteLengthMatches() throws IOException {
        String src = Files.readString(FRONTEND_MODAL, StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("const NOTE_MAX = (\\d+);").matcher(src);
        assertTrue(m.find(), "khong tim thay NOTE_MAX trong CancelOrderModal.jsx");
        assertEquals(OrderCancellationService.NOTE_MAX_LENGTH, Integer.parseInt(m.group(1)));
    }
}
