package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.booking.BookingService;
import vn.rikkei.cinemabox.booking.CreateBookingRequest;
import vn.rikkei.cinemabox.payment.PaymentFailedException;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@SpringBootTest
class BookingServiceTest {

    @Autowired
    private BookingService bookingService;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    void thanhToanLoi_hoanTacGheVaKhongLuuVe() {
        Showtime showtime = showtimeRepository.findAll().get(0);
        int seatsBefore = showtime.getAvailableSeats();
        long countBefore = bookingRepository.count();

        showtime.setPrice(300_000L);
        showtimeRepository.save(showtime);

        assertThrows(PaymentFailedException.class, () ->
                bookingService.create(new CreateBookingRequest(1L, showtime.getId(), 5))
        );

        Showtime after = showtimeRepository.findById(showtime.getId()).orElseThrow();
        assertEquals(seatsBefore, after.getAvailableSeats());
        assertEquals(countBefore, bookingRepository.count());
    }

    @Test
    void datVeDongThoi_khongBanVuotSoGhe() throws InterruptedException {
        Showtime showtime = showtimeRepository.findAll().get(1);
        showtime.setPrice(50_000L);
        showtime.setAvailableSeats(5);
        showtimeRepository.save(showtime);

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    bookingService.create(new CreateBookingRequest(1L, showtime.getId(), 1));
                    successCount.incrementAndGet();
                } catch (Exception ignored) {
                }
            }));
        }

        ready.await();
        start.countDown();
        for (Future<?> f : futures) {
            try {
                f.get();
            } catch (ExecutionException ignored) {
            }
        }
        pool.shutdown();

        Showtime after = showtimeRepository.findById(showtime.getId()).orElseThrow();
        assertEquals(5, successCount.get());
        assertEquals(0, after.getAvailableSeats());
    }
}
