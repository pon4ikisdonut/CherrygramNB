package uz.unnarsx.cherrygram.core;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.Layout;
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
    public static final int ROLE_NONE = 0;
    public static final int ROLE_DEVELOPER = 1;
    public static final int ROLE_SUPPORTER = 2;
    public static final int ROLE_OFFICIAL = 3;

    public static final int COLOR_DEVELOPER = 0xFF9255E8;
    public static final int COLOR_SUPPORTER = 0xFFF14E98;
    public static final int COLOR_OFFICIAL = 0xFFF5B700;
    public static final int COLOR_OFFICIAL_FOREGROUND = 0xFF231A00;

    private static final String DEVS = "adm.txt";
    private static final String SUPPORTERS = "prem.txt";
    private static final String OFFICIAL = "offc.txt";
    private static final int MAX_BYTES = 128 * 1024;
    private static final long REFRESH_MS = TimeUnit.HOURS.toMillis(6);
    private static final long RETRY_MS = TimeUnit.MINUTES.toMillis(15);
    private static final long[] EMPTY = new long[0];
    private static volatile ClientBadges current = new ClientBadges(EMPTY, EMPTY, EMPTY);
    private static long nextCheck;
    private static volatile int revision;
    private final long[] developers;
    private final long[] supporters;
    private final long[] official;

    public static int revision() {
        return revision;
    }

    private ClientBadges(long[] developers, long[] supporters, long[] official) {
        this.developers = developers;
        this.supporters = supporters;
        this.official = official;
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
                long[] offc = cached(cache, OFFICIAL);
                publish(devs, fans, offc);
                long[] newDevs = refresh(cache, DEVS, devs);
                long[] newFans = refresh(cache, SUPPORTERS, fans);
                long[] newOffc = refresh(cache, OFFICIAL, offc);
                publish(newDevs != null ? newDevs : devs, newFans != null ? newFans : fans, newOffc != null ? newOffc : offc);
                if (newDevs != null && newFans != null && newOffc != null) {
                    delay = Math.min(Math.min(remaining(cache, DEVS), remaining(cache, SUPPORTERS)), remaining(cache, OFFICIAL));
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

    private static void publish(long[] devs, long[] fans, long[] offc) {
        AndroidUtilities.runOnUIThread(() -> {
            if (Arrays.equals(current.developers, devs) && Arrays.equals(current.supporters, fans) && Arrays.equals(current.official, offc)) return;
            current = new ClientBadges(devs, fans, offc);
            revision++;
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (!UserConfig.getInstance(account).isClientActivated()) continue;
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces,
                        MessagesController.UPDATE_MASK_NAME | MessagesController.UPDATE_MASK_CHAT_NAME | MessagesController.UPDATE_MASK_CLIENT_BADGES);
            }
        });
    }

    public static int role(long dialogId) {
        ClientBadges badges = current;
        if (dialogId == 0 || (badges.developers.length == 0 && badges.supporters.length == 0 && badges.official.length == 0)) return ROLE_NONE;
        if (HiddenUsers.mode(dialogId) != HiddenUsers.VISIBLE) return ROLE_NONE;
        if (Arrays.binarySearch(badges.official, dialogId) >= 0) return ROLE_OFFICIAL;
        if (Arrays.binarySearch(badges.developers, dialogId) >= 0) return ROLE_DEVELOPER;
        if (Arrays.binarySearch(badges.supporters, dialogId) >= 0) return ROLE_SUPPORTER;
        return ROLE_NONE;
    }

    public static boolean isOfficial(long dialogId) {
        ClientBadges badges = current;
        return dialogId != 0 && badges.official.length != 0
                && HiddenUsers.mode(dialogId) == HiddenUsers.VISIBLE
                && Arrays.binarySearch(badges.official, dialogId) >= 0;
    }

    public static int colorForRole(int role) {
        if (role == ROLE_OFFICIAL) return COLOR_OFFICIAL;
        if (role == ROLE_DEVELOPER) return COLOR_DEVELOPER;
        if (role == ROLE_SUPPORTER) return COLOR_SUPPORTER;
        return 0;
    }

    public static int color(long dialogId) {
        return colorForRole(role(dialogId));
    }

    public static long peerId(TLRPC.User user, TLRPC.Chat chat) {
        if (user != null) return user.id;
        if (chat == null) return 0;
        return chat.broadcast || isOfficial(-chat.id) ? -chat.id : 0;
    }

    public static CharSequence name(CharSequence text, long dialogId) {
        return append(text, dialogId, role(dialogId));
    }

    public static CharSequence ellipsize(CharSequence text, TextPaint paint, int width, long dialogId) {
        int role = role(dialogId);
        int reserved = role == ROLE_NONE ? 0 : BadgeSpan.width(paint);
        return append(TextUtils.ellipsize(text, paint, Math.max(0, width - reserved), TextUtils.TruncateAt.END), dialogId, role);
    }

    private static CharSequence append(CharSequence name, long dialogId, int role) {
        if (role == ROLE_NONE || TextUtils.isEmpty(name)) return name;
        if (name instanceof Spanned && name.charAt(name.length() - 1) == '\uFFFC'
                && ((Spanned) name).getSpans(name.length() - 1, name.length(), BadgeSpan.class).length != 0) return name;
        SpannableStringBuilder result = new SpannableStringBuilder(name);
        result.append('\uFFFC');
        result.setSpan(new BadgeSpan(dialogId, role), name.length(), result.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    /**
     * Hit-tests any {@link BadgeSpan} inside the given {@link Layout} using layout-local coordinates.
     * Returns the badge's peer dialogId, or 0 if the point is not inside a badge.
     */
    public static long findBadgePeerAt(Layout layout, float textX, float textY, float slop) {
        return findBadgePeerAt(layout, textX, textY, slop, Float.POSITIVE_INFINITY);
    }

    /**
     * Hit-tests any {@link BadgeSpan} inside the given {@link Layout} using layout-local coordinates,
     * clamping the right hit edge to {@code maxRightX} so adjacent clickable icons keep their touch area.
     */
    public static long findBadgePeerAt(Layout layout, float textX, float textY, float slop, float maxRightX) {
        if (layout == null) return 0;
        CharSequence text = layout.getText();
        if (!(text instanceof Spanned)) return 0;
        Spanned spanned = (Spanned) text;
        BadgeSpan[] spans = spanned.getSpans(0, spanned.length(), BadgeSpan.class);
        if (spans == null || spans.length == 0) return 0;
        RectF bounds = new RectF();
        for (int i = spans.length - 1; i >= 0; i--) {
            BadgeSpan span = spans[i];
            if (getBadgeBounds(layout, spanned, span, bounds)) {
                bounds.inset(-slop, -slop);
                if (bounds.right > maxRightX) {
                    bounds.right = maxRightX;
                }
                if (bounds.contains(textX, textY)) {
                    return span.dialogId;
                }
            }
        }
        return 0;
    }

    /**
     * Returns the peer dialogId of the last {@link BadgeSpan} in {@code text}, or 0 if none is present.
     */
    public static long findBadgePeerId(CharSequence text) {
        if (!(text instanceof Spanned)) return 0;
        Spanned spanned = (Spanned) text;
        BadgeSpan[] spans = spanned.getSpans(0, spanned.length(), BadgeSpan.class);
        if (spans == null || spans.length == 0) return 0;
        return spans[spans.length - 1].dialogId;
    }

    public static boolean getBadgeBounds(Layout layout, Spanned spanned, BadgeSpan span, RectF out) {
        if (layout == null || spanned == null || span == null || out == null) return false;
        CharSequence text = layout.getText();
        if (text == null) return false;
        int start = spanned.getSpanStart(span);
        int end = spanned.getSpanEnd(span);
        if (start < 0 || start >= text.length()) return false;
        int line = layout.getLineForOffset(start);
        int top = layout.getLineTop(line);
        int bottom = layout.getLineBottom(line);
        float w = BadgeSpan.width(layout.getPaint());
        float x1 = layout.getPrimaryHorizontal(start);
        if (end > start && end <= text.length() && layout.getLineForOffset(Math.min(end, text.length() - 1)) == line) {
            float x2 = layout.getPrimaryHorizontal(end);
            if (Math.abs(x2 - x1) >= w * 0.5f) {
                out.set(Math.min(x1, x2), top, Math.max(x1, x2), bottom);
                return true;
            }
        }
        if (layout.isRtlCharAt(start)) {
            out.set(x1 - w, top, x1, bottom);
        } else {
            out.set(x1, top, x1 + w, bottom);
        }
        return true;
    }

    public interface OnBadgeClickListener {
        void onBadgeClick(long dialogId);
    }

    public static final class BadgeSpan extends ReplacementSpan {
        private static final Bitmap LOGO = BitmapFactory.decodeResource(ApplicationLoader.applicationContext.getResources(), R.drawable.cgnb_foreground);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF target = new RectF();
        public final long dialogId;
        public final int role;
        public final int color;

        BadgeSpan(long dialogId, int role) {
            this.dialogId = dialogId;
            this.role = role;
            this.color = colorForRole(role);
            fill.setColor(this.color);
            if (role == ROLE_OFFICIAL) {
                icon.setColorFilter(new PorterDuffColorFilter(COLOR_OFFICIAL_FOREGROUND, PorterDuff.Mode.SRC_IN));
            }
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
            icon.setAlpha(paint.getAlpha());
            canvas.drawCircle(cx, cy, radius, fill);
            float half = radius * 1.16f;
            target.set(cx - half, cy - half, cx + half, cy + half);
            if (LOGO != null) canvas.drawBitmap(LOGO, null, target, icon);
        }
    }
}
