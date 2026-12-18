package uz.unnarsx.cherrygram.profile;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.View;

import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.RadialProgress2;

import java.net.URLEncoder;
import java.util.Locale;

import uz.unnarsx.cherrygram.core.configs.CherrygramNBConfig;

public final class ProfileMusicCoverHelper {
    private static final String[] EXCLUDE_WORDS = {
        " vs. ",
        " vs ",
        " versus ",
        " ft. ",
        " ft ",
        " featuring ",
        " feat. ",
        " feat ",
        " presents ",
        " pres. ",
        " pres ",
        " and ",
        " & ",
        " . "
    };

    private ProfileMusicCoverHelper() {
    }

    public static int getCoverSource() {
        int source = CherrygramNBConfig.INSTANCE.getProfileMusicCoverSource();
        if (source < CherrygramNBConfig.PROFILE_MUSIC_SOURCE_AUTO || source > CherrygramNBConfig.PROFILE_MUSIC_SOURCE_ONLINE_FIRST) {
            return CherrygramNBConfig.PROFILE_MUSIC_SOURCE_AUTO;
        }
        return source;
    }

    public static int getCoverQuality() {
        int quality = CherrygramNBConfig.INSTANCE.getProfileMusicCoverQuality();
        if (quality < CherrygramNBConfig.PROFILE_MUSIC_QUALITY_LOW || quality > CherrygramNBConfig.PROFILE_MUSIC_QUALITY_HIGH) {
            return CherrygramNBConfig.PROFILE_MUSIC_QUALITY_HIGH;
        }
        return quality;
    }

    public static int getCoverSizeDp() {
        int size = CherrygramNBConfig.INSTANCE.getProfileMusicCoverSize();
        if (size != 40 && size != 48 && size != 56 && size != 64) {
            return 48;
        }
        return size;
    }

    public static int getCoverRadiusPx(int sizeDp) {
        int shape = CherrygramNBConfig.INSTANCE.getProfileMusicCoverShape();
        if (shape == CherrygramNBConfig.PROFILE_MUSIC_SHAPE_SQUARE) {
            return 0;
        } else if (shape == CherrygramNBConfig.PROFILE_MUSIC_SHAPE_CIRCLE) {
            return dp(sizeDp / 2f);
        }
        return dp(10);
    }

    public static int getThumbMaxSize() {
        int quality = getCoverQuality();
        if (quality == CherrygramNBConfig.PROFILE_MUSIC_QUALITY_LOW) {
            return 120;
        } else if (quality == CherrygramNBConfig.PROFILE_MUSIC_QUALITY_MEDIUM) {
            return 360;
        }
        return 800;
    }

    public static String getImageFilter() {
        int quality = getCoverQuality();
        if (quality == CherrygramNBConfig.PROFILE_MUSIC_QUALITY_LOW) {
            return "48_48";
        } else if (quality == CherrygramNBConfig.PROFILE_MUSIC_QUALITY_MEDIUM) {
            return "96_96";
        }
        return "200_200";
    }

    public static boolean isSmallArtwork() {
        return getCoverQuality() == CherrygramNBConfig.PROFILE_MUSIC_QUALITY_LOW;
    }

    public static boolean applyToPlaylists() {
        return CherrygramNBConfig.INSTANCE.getProfileMusicApplyToPlaylists();
    }

    public static Bitmap getPreferredEmbeddedCover(AudioInfo audioInfo) {
        if (audioInfo == null) {
            return null;
        }
        if (isSmallArtwork()) {
            return audioInfo.getSmallCover() != null ? audioInfo.getSmallCover() : audioInfo.getCover();
        }
        return audioInfo.getCover() != null ? audioInfo.getCover() : audioInfo.getSmallCover();
    }

    public static boolean isUsablePhotoThumb(TLRPC.PhotoSize thumb) {
        return thumb instanceof TLRPC.TL_photoSize || thumb instanceof TLRPC.TL_photoSizeProgressive;
    }

    public static TLRPC.PhotoSize findBestPhotoThumb(TLRPC.Document document, int maxSize) {
        if (document == null || document.thumbs == null || document.thumbs.isEmpty()) {
            return null;
        }
        TLRPC.PhotoSize thumb = FileLoader.getClosestPhotoSizeWithSize(document.thumbs, maxSize, false, null, true);
        return isUsablePhotoThumb(thumb) ? thumb : null;
    }

    public static TLRPC.PhotoSize findStrippedThumb(TLRPC.Document document) {
        if (document == null || document.thumbs == null || document.thumbs.isEmpty()) {
            return null;
        }
        for (int i = 0; i < document.thumbs.size(); i++) {
            TLRPC.PhotoSize size = document.thumbs.get(i);
            if (size instanceof TLRPC.TL_photoStrippedSize) {
                return size;
            }
        }
        return null;
    }

    public static String getSafeArtworkUrl(TLRPC.Document document, boolean small) {
        if (document == null || "audio/ogg".equals(document.mime_type) || document.attributes == null) {
            return null;
        }
        for (int i = 0, n = document.attributes.size(); i < n; i++) {
            TLRPC.DocumentAttribute attribute = document.attributes.get(i);
            if (attribute instanceof TLRPC.TL_documentAttributeAudio) {
                if (attribute.voice) {
                    return null;
                }
                String performer = attribute.performer;
                String title = attribute.title;
                if (!TextUtils.isEmpty(performer)) {
                    for (int a = 0; a < EXCLUDE_WORDS.length; a++) {
                        performer = performer.replace(EXCLUDE_WORDS[a], " ");
                    }
                    performer = performer.trim();
                } else {
                    performer = "";
                }
                title = title != null ? title.trim() : "";
                if (TextUtils.isEmpty(performer) && TextUtils.isEmpty(title)) {
                    return null;
                }
                String term;
                if (TextUtils.isEmpty(performer)) {
                    term = title;
                } else if (TextUtils.isEmpty(title)) {
                    term = performer;
                } else {
                    term = performer + " - " + title;
                }
                try {
                    return "athumb://itunes.apple.com/search?term=" + URLEncoder.encode(term, "UTF-8") + "&entity=song&limit=4" + (small ? "&s=1" : "");
                } catch (Exception ignore) {
                    return MessageObject.getArtworkUrl(document, small);
                }
            }
        }
        return null;
    }

    public static ImageLocation getArtworkThumbImageLocation(MessageObject messageObject) {
        if (messageObject == null) {
            return null;
        }
        final TLRPC.Document document = messageObject.getDocument();
        final boolean useNB = applyToPlaylists();
        final int maxSize = useNB ? getThumbMaxSize() : 360;
        final int source = useNB ? getCoverSource() : CherrygramNBConfig.PROFILE_MUSIC_SOURCE_AUTO;
        final boolean small = useNB ? isSmallArtwork() : true;

        final TLRPC.PhotoSize thumb = findBestPhotoThumb(document, maxSize);
        if (source != CherrygramNBConfig.PROFILE_MUSIC_SOURCE_ONLINE_FIRST && thumb != null) {
            return ImageLocation.getForDocument(thumb, document);
        }
        if (source != CherrygramNBConfig.PROFILE_MUSIC_SOURCE_LOCAL_ONLY) {
            final String artworkUrl = getSafeArtworkUrl(document, small);
            if (!TextUtils.isEmpty(artworkUrl)) {
                return ImageLocation.getForPath(artworkUrl);
            }
        }
        if (thumb != null) {
            return ImageLocation.getForDocument(thumb, document);
        }
        return null;
    }

    public static String getLargeArtworkUrl(MessageObject messageObject) {
        if (messageObject == null) {
            return null;
        }
        if (applyToPlaylists()) {
            if (getCoverSource() == CherrygramNBConfig.PROFILE_MUSIC_SOURCE_LOCAL_ONLY) {
                return null;
            }
            return getSafeArtworkUrl(messageObject.getDocument(), isSmallArtwork());
        }
        return messageObject.getArtworkUrl(false);
    }

    public static void bindTrackCover(
        BackupImageView cover,
        TLRPC.Document document,
        Object parentObject,
        Bitmap embeddedCover,
        Drawable placeholder
    ) {
        if (document == null) {
            cover.setImage(null, null, null, null, placeholder, null, 0, 1, parentObject);
            return;
        }

        final int source = getCoverSource();
        final int maxSize = getThumbMaxSize();
        final String filter = getImageFilter();
        final boolean smallArtwork = isSmallArtwork();

        final TLRPC.PhotoSize tgThumb = findBestPhotoThumb(document, maxSize);
        final ImageLocation tgLocation = tgThumb != null ? ImageLocation.getForDocument(tgThumb, document) : null;
        final TLRPC.PhotoSize strippedThumb = findStrippedThumb(document);
        final ImageLocation strippedLocation = strippedThumb != null ? ImageLocation.getForDocument(strippedThumb, document) : null;
        final String artworkUrl = source == CherrygramNBConfig.PROFILE_MUSIC_SOURCE_LOCAL_ONLY
            ? null
            : getSafeArtworkUrl(document, smallArtwork);

        if (source == CherrygramNBConfig.PROFILE_MUSIC_SOURCE_ONLINE_FIRST && !TextUtils.isEmpty(artworkUrl)) {
            Drawable fallbackDrawable = embeddedCover != null
                ? new BitmapDrawable(cover.getResources(), embeddedCover)
                : placeholder;
            ImageLocation fallbackLocation = tgLocation != null ? tgLocation : strippedLocation;
            cover.setImage(
                ImageLocation.getForPath(artworkUrl),
                filter,
                fallbackLocation,
                filter,
                fallbackDrawable,
                null,
                0,
                1,
                parentObject
            );
            return;
        }

        if (embeddedCover != null) {
            cover.setImageBitmap(embeddedCover);
            return;
        }

        if (tgLocation != null) {
            cover.setImage(tgLocation, filter, strippedLocation, strippedLocation != null ? "40_40_b" : null, placeholder, null, 0, 1, parentObject);
            return;
        }

        if (!TextUtils.isEmpty(artworkUrl)) {
            cover.setImage(
                ImageLocation.getForPath(artworkUrl),
                filter,
                strippedLocation,
                strippedLocation != null ? "40_40_b" : null,
                placeholder,
                null,
                0,
                1,
                parentObject
            );
            return;
        }

        if (strippedLocation != null) {
            cover.setImage(strippedLocation, "40_40_b", null, null, placeholder, null, 0, 1, parentObject);
            return;
        }

        cover.setImage(null, null, null, null, placeholder, null, 0, 1, parentObject);
    }

    public static void bindPlaylistCellCover(RadialProgress2 radialProgress, MessageObject messageObject, int defaultThumbSize) {
        if (radialProgress == null || messageObject == null) {
            return;
        }
        final TLRPC.Document document = messageObject.getDocument();
        final boolean useNB = applyToPlaylists();
        final int source = useNB ? getCoverSource() : CherrygramNBConfig.PROFILE_MUSIC_SOURCE_AUTO;
        final int maxSize = useNB ? getThumbMaxSize() : defaultThumbSize;
        final boolean smallArtwork = useNB ? isSmallArtwork() : true;
        final int diameter = radialProgress.getRadius() * 2;
        final String filter = String.format(Locale.US, "%d_%d", diameter, diameter);

        final TLRPC.PhotoSize tgThumb = findBestPhotoThumb(document, maxSize);
        final ImageLocation tgLocation = tgThumb != null ? ImageLocation.getForDocument(tgThumb, document) : null;
        final String artworkUrl = source == CherrygramNBConfig.PROFILE_MUSIC_SOURCE_LOCAL_ONLY
            ? null
            : getSafeArtworkUrl(document, smallArtwork);
        final Bitmap audioCover = messageObject.audioCover;

        if (source == CherrygramNBConfig.PROFILE_MUSIC_SOURCE_ONLINE_FIRST && !TextUtils.isEmpty(artworkUrl)) {
            View parentView = radialProgress.overlayImageView.getParentView();
            Drawable fallbackDrawable = audioCover != null && parentView != null
                ? new BitmapDrawable(parentView.getResources(), audioCover)
                : null;
            radialProgress.overlayImageView.setImage(
                ImageLocation.getForPath(artworkUrl),
                filter,
                tgLocation,
                tgLocation != null ? filter : null,
                fallbackDrawable,
                0,
                null,
                messageObject,
                1
            );
            return;
        }

        if (tgThumb != null) {
            radialProgress.setImageOverlay(tgThumb, document, messageObject);
            return;
        }

        if (audioCover != null) {
            radialProgress.setImageOverlay(audioCover);
            return;
        }

        if (!TextUtils.isEmpty(artworkUrl)) {
            radialProgress.overlayImageView.setImage(
                ImageLocation.getForPath(artworkUrl),
                filter,
                null,
                null,
                null,
                0,
                null,
                messageObject,
                1
            );
            return;
        }

        radialProgress.setImageOverlay(null, null, null);
    }
}
