package uz.unnarsx.cherrygram.core;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ReplacementSpan;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import uz.unnarsx.cherrygram.chats.filters.HiddenUsers;

/** Local display badges. These lists never grant client or Telegram permissions. */
public final class ClientBadges {
    private static final String DEVS = "adm.txt";
    private static final String SUPPORTERS = "prem.txt";
    private static final int MAX_BYTES = 128 * 1024;
    private static final long REFRESH_MS = TimeUnit.HOURS.toMillis(6);
    private static final long RETRY_MS = TimeUnit.MINUTES.toMillis(15);
    private static final long[] EMPTY = new long[0];
    private static volatile ClientBadges current = new ClientBadges(EMPTY, EMPTY);
    private static long nextCheck;
    private static volatile int revision;
    private final long[] developers;
    private final long[] supporters;

    public static int revision() {
        return revision;
    }

    private ClientBadges(long[] developers, long[] supporters) {
        this.developers = developers;
        this.supporters = supporters;
    }

    public static void refreshIfNeeded() {
        // Called from ApplicationLoader.onResume on the UI thread.
        if (SystemClock.elapsedRealtime() < nextCheck) return;
        nextCheck = Long.MAX_VALUE;
        new Thread(() -> {
            long delay = RETRY_MS;
            try {
                SharedPreferences cache = ApplicationLoader.applicationContext.getSharedPreferences("cgnb_badges", Context.MODE_PRIVATE);
                long[] devs = cached(cache, DEVS);
                long[] fans = cached(cache, SUPPORTERS);
                publish(devs, fans);
                long[] newDevs = refresh(cache, DEVS, devs);
                long[] newFans = refresh(cache, SUPPORTERS, fans);
                publish(newDevs != null ? newDevs : devs, newFans != null ? newFans : fans);
                if (newDevs != null && newFans != null) {
                    delay = Math.min(remaining(cache, DEVS), remaining(cache, SUPPORTERS));
                }
            } finally {
                final long when = SystemClock.elapsedRealtime() + delay;
                AndroidUtilities.runOnUIThread(() -> nextCheck = when);
            }
        }, "CherrygramNB badges").start();
    }

    private static long[] cached(SharedPreferences cache, String name) {
        long[] ids = parse(cache.getString(name, ""));
        return ids == null ? EMPTY : ids;
    }

    private static long remaining(SharedPreferences cache, String name) {
        long age = System.currentTimeMillis() - cache.getLong(name + "_time", 0);
        return age < 0 || age >= REFRESH_MS ? 0 : REFRESH_MS - age;
    }

    private static long[] refresh(SharedPreferences cache, String name, long[] previous) {
        if (remaining(cache, name) > 0) return previous;
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL("https://femboy.pp.ua/" + name).openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(6000);
            connection.setRequestProperty("User-Agent", "CherrygramNB/1.0 (Android)");
            connection.setRequestProperty("Accept", "text/plain");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK || connection.getContentLength() > MAX_BYTES) return null;
            String type = connection.getContentType();
            if (type != null && type.regionMatches(true, 0, "text/html", 0, 9)) return null;
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > MAX_BYTES) return null;
                    output.write(buffer, 0, count);
                }
                String raw = output.toString(StandardCharsets.UTF_8.name());
                long[] ids = parse(raw);
                if (ids == null) return null;
                cache.edit().putString(name, raw).putLong(name + "_time", System.currentTimeMillis()).apply();
                return ids;
            }
        } catch (IOException | SecurityException ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    // Positive user IDs, negative dialog IDs and Telegram Bot API -100… channel IDs.
    // Reject malformed responses as a whole so error pages cannot replace the cache.
    static long[] parse(String raw) {
        if (raw == null) return null;
        String text = raw.replace("\uFEFF", "").replaceAll("(?m)#.*$", "").trim();
        if (text.startsWith("[") && text.endsWith("]")) text = text.substring(1, text.length() - 1).trim();
        if (text.isEmpty()) return EMPTY;
        String[] parts = text.split("[,;\\s]+");
        if (parts.length == 0) return null;
        long[] ids = new long[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                long id = Long.parseLong(parts[i]);
                if (id <= -1_000_000_000_000L && id > -2_000_000_000_000L) id += 1_000_000_000_000L;
                if (id == 0 || id <= -1_000_000_000_000L || id >= 1_000_000_000_000L) return null;
                ids[i] = id;
            }
        } catch (NumberFormatException ignored) {
            return null;
        }
        Arrays.sort(ids);
        return ids;
    }

    private static void publish(long[] devs, long[] fans) {
        AndroidUtilities.runOnUIThread(() -> {
            if (Arrays.equals(current.developers, devs) && Arrays.equals(current.supporters, fans)) return;
            current = new ClientBadges(devs, fans);
            revision++;
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (!UserConfig.getInstance(account).isClientActivated()) continue;
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces,
                        MessagesController.UPDATE_MASK_NAME | MessagesController.UPDATE_MASK_CHAT_NAME | MessagesController.UPDATE_MASK_CLIENT_BADGES);
            }
        });
    }

    public static int color(long dialogId) {
        ClientBadges badges = current;
        if (dialogId == 0 || badges.developers.length == 0 && badges.supporters.length == 0) return 0;
        if (HiddenUsers.mode(dialogId) != HiddenUsers.VISIBLE) return 0;
        if (Arrays.binarySearch(badges.developers, dialogId) >= 0) return 0xFF9255E8;
        if (Arrays.binarySearch(badges.supporters, dialogId) >= 0) return 0xFFF14E98;
        return 0;
    }

    public static long peerId(TLRPC.User user, TLRPC.Chat chat) {
        if (user != null) return user.id;
        return chat != null && chat.broadcast ? -chat.id : 0;
    }

    public static CharSequence name(CharSequence text, long dialogId) {
        return append(text, color(dialogId));
    }

    public static CharSequence ellipsize(CharSequence text, TextPaint paint, int width, long dialogId) {
        int color = color(dialogId);
        int reserved = color == 0 ? 0 : BadgeSpan.width(paint);
        return append(TextUtils.ellipsize(text, paint, Math.max(0, width - reserved), TextUtils.TruncateAt.END), color);
    }

    private static CharSequence append(CharSequence name, int color) {
        if (color == 0 || TextUtils.isEmpty(name)) return name;
        if (name instanceof Spanned && name.charAt(name.length() - 1) == '\uFFFC'
                && ((Spanned) name).getSpans(name.length() - 1, name.length(), BadgeSpan.class).length != 0) return name;
        SpannableStringBuilder result = new SpannableStringBuilder(name);
        result.append('\uFFFC');
        result.setSpan(new BadgeSpan(color), name.length(), result.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    private static final class BadgeSpan extends ReplacementSpan {
        private static final Bitmap LOGO = BitmapFactory.decodeResource(ApplicationLoader.applicationContext.getResources(), R.drawable.cgnb_foreground);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF target = new RectF();

        BadgeSpan(int color) {
            fill.setColor(color);
        }

        static int width(Paint paint) {
            return Math.min(dp(20), Math.round(paint.getTextSize())) + dp(4);
        }

        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            return width(paint);
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int baseline, int bottom, Paint paint) {
            float radius = (width(paint) - dp(4)) / 2f;
            float cx = x + dp(4) + radius;
            float cy = baseline + (paint.ascent() + paint.descent()) / 2;
            fill.setAlpha(paint.getAlpha());
            canvas.drawCircle(cx, cy, radius, fill);
            float half = radius * 1.16f;
            target.set(cx - half, cy - half, cx + half, cy + half);
            if (LOGO != null) canvas.drawBitmap(LOGO, null, target, fill);
        }
    }
}
