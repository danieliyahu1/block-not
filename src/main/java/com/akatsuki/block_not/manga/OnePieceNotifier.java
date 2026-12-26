package com.akatsuki.block_not.manga;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import com.akatsuki.block_not.telegram.TelegramClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OnePieceNotifier {

    private static final Logger log = LoggerFactory.getLogger(OnePieceNotifier.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Jerusalem");
    private static final Set<DayOfWeek> ALLOWED_DAYS = EnumSet.of(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY);

    private final MangaTrackerClient mangaTrackerClient;
    private final OnePieceChapterParser chapterParser;
    private final TelegramClient telegramClient;
    private final AtomicInteger lastNotifiedChapter;

    public OnePieceNotifier(MangaTrackerClient mangaTrackerClient, OnePieceChapterParser chapterParser, TelegramClient telegramClient) {
        this.mangaTrackerClient = mangaTrackerClient;
        this.chapterParser = chapterParser;
        this.telegramClient = telegramClient;
        this.lastNotifiedChapter = new AtomicInteger(0);
    }

    @Scheduled(fixedDelayString = "${blocknot.manga.poll-delay-ms:1800000}", initialDelayString = "5000")
    public void checkForNewChapter() {
        if (!ALLOWED_DAYS.contains(ZonedDateTime.now(ZONE).getDayOfWeek())) {
            return;
        }
        try {
            String html = mangaTrackerClient.fetchPage();
            OnePieceChapterParser.ChapterInfo latest = chapterParser.parseLatestChapter(html);

            if (latest == null) {
                log.warn("{} | Could not parse latest One Piece chapter from page", Instant.now());
                return;
            }

            int currentChapter = latest.getNumber();
            int lastNotified = lastNotifiedChapter.get();

            log.info("{} | Latest chapter on site: {} — Last notified: {}", Instant.now(), currentChapter, lastNotified);

            if (currentChapter > lastNotified) {
                String message = "\uD83D\uDCDA New One Piece chapter: " + latest.toString() + "\n\uD83D\uDD17 " + latest.getUrl();
                telegramClient.sendMessage(message);
                lastNotifiedChapter.set(currentChapter);
                log.info("{} | Notified about chapter {} ({})", Instant.now(), currentChapter, latest.getTitle());
            }

        } catch (Exception ex) {
            log.error("{} | Failed to check for new One Piece chapter: {}", Instant.now(), ex.getMessage());
        }
    }
}
