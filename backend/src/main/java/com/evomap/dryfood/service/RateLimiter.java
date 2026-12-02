package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.ConflictException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gioi han tan suat goi API theo khoa (nguoi dung hoac dia chi IP).
 *
 * <p>Dung de chan do ma giam gia: khong gioi han thi mot nguoi co the thu hang
 * nghin ma moi phut.
 *
 * <p>Luu trong bo nho, khong dung Redis: pham vi mot tien trinh. Neu chay nhieu
 * ban sao sau mot bo can bang tai thi moi ban sao co bo dem rieng, gioi han thuc
 * te se rong hon cau hinh. Voi quy mo cua hang hien tai thi chap nhan duoc, va
 * day la gioi han chong do ma chu khong phai rang buoc bao mat.
 */
@Service
public class RateLimiter {

    private static final int MAX_KEYS = 10_000; // chan ro ri bo nho khi bi tan cong

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final int maxHits;
    private final long windowMillis;

    public RateLimiter(@Value("${app.rate-limit.voucher-validate.max:20}") int maxHits,
                       @Value("${app.rate-limit.voucher-validate.window-seconds:60}") long windowSeconds) {
        this.maxHits = Math.max(1, maxHits);
        this.windowMillis = Math.max(1, windowSeconds) * 1000L;
    }

    /**
     * Ghi nhan mot lan goi. Vuot nguong thi nem loi (tra 409 cho client).
     *
     * @throws ConflictException khi vuot qua so lan cho phep trong cua so thoi gian
     */
    public void check(String bucket, String key) {
        String mapKey = bucket + "|" + key;
        long now = System.currentTimeMillis();

        if (hits.size() > MAX_KEYS) {
            hits.clear(); // don gian nhat: xoa het thay vi chon nan nhan
        }

        Deque<Long> times = hits.computeIfAbsent(mapKey, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && now - times.peekFirst() > windowMillis) {
                times.pollFirst();
            }
            if (times.size() >= maxHits) {
                long waitSec = Math.max(1, (windowMillis - (now - times.peekFirst()) + 999) / 1000);
                throw new ConflictException(
                        "Bạn đã thử quá nhiều lần. Vui lòng chờ " + waitSec + " giây rồi thử lại.");
            }
            times.addLast(now);
        }
    }
}
