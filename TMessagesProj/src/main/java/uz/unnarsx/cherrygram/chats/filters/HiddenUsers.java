package uz.unnarsx.cherrygram.chats.filters;

import org.telegram.messenger.ContactsController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import uz.unnarsx.cherrygram.core.configs.CherrygramNBConfig;

/** Local presentation policy. Telegram's peer objects and stored messages keep their real IDs. */
public final class HiddenUsers {
    public static final int VISIBLE = 0, SPOILER = 1, HIDDEN = 2;

    private static final Pattern USER_LINK = Pattern.compile("(?i)^(?:https?://)?(?:t\\.me|telegram\\.me)/([a-z0-9_]+)/?(?:[?#].*)?$");
    private static final Pattern USER_ID_LINK = Pattern.compile("(?i)^tg://user\\?id=([0-9]+)$");

    private HiddenUsers() {}

    public static boolean enabled() {
        return CherrygramNBConfig.hasHiddenUsers();
    }

    public static int mode(long userId) {
        if (userId <= 0) return VISIBLE;
        return CherrygramNBConfig.userHidingMode(userId);
    }

    public static int dialogMode(int account, long id) {
        if (!enabled()) return VISIBLE;
        if (DialogObject.isEncryptedDialog(id)) {
            TLRPC.EncryptedChat chat = MessagesController.getInstance(account).getEncryptedChat(DialogObject.getEncryptedChatId(id));
            return chat == null ? VISIBLE : mode(chat.user_id);
        }
        return mode(id);
    }

    /** Return the existing list for read-only use unless a row actually needs hiding. */
    public static <T> ArrayList<T> visiblePeers(int account, ArrayList<T> source, ToLongFunction<T> dialogId) {
        if (source == null || !CherrygramNBConfig.hasCompletelyHiddenUsers()) return source;
        ArrayList<T> result = null;
        for (int i = 0, count = source.size(); i < count; i++) {
            T peer = source.get(i);
            if (peer == null || dialogMode(account, dialogId.applyAsLong(peer)) == HIDDEN) {
                if (result == null) {
                    result = new ArrayList<>(count - 1);
                    for (int j = 0; j < i; j++) result.add(source.get(j));
                }
            } else if (result != null) {
                result.add(peer);
            }
        }
        return result == null ? source : result;
    }

    /** Telegram paginates by the last received peer and message, including hidden rows. */
    public static final class SearchCursor {
        private int messageId;
        private long peerId;
        private int hidden;

        public void reset() {
            messageId = hidden = 0;
            peerId = 0;
        }

        public int messageId() { return messageId; }
        public long peerId() { return peerId; }

        public int visibleTotal(int serverTotal, int visible) {
            return Math.max(visible, serverTotal - hidden);
        }

        /** Takes ownership of a single results page. Returns false at the end or on a repeated cursor. */
        public boolean filterPage(ArrayList<MessageObject> page, boolean canMaskPreview) {
            if (page.isEmpty()) return false;
            MessageObject last = page.get(page.size() - 1);
            int nextMessage = last.getId();
            long nextPeer = last.getDialogId();
            if (messageId == nextMessage && peerId == nextPeer) {
                page.clear();
                return false;
            }
            messageId = nextMessage;
            peerId = nextPeer;
            if (enabled()) {
                int count = page.size();
                page.removeIf(message -> {
                    int mode = messageMode(message);
                    return mode == HIDDEN || mode == SPOILER && !canMaskPreview;
                });
                hidden += count - page.size();
            }
            return true;
        }
    }

    public static long userId(Object object) {
        if (object instanceof TLRPC.User) return ((TLRPC.User) object).id;
        if (object instanceof TLRPC.EncryptedChat) return ((TLRPC.EncryptedChat) object).user_id;
        if (object instanceof TLRPC.ChatParticipant) return ((TLRPC.ChatParticipant) object).user_id;
        if (object instanceof TLRPC.ChannelParticipant) return peerId(((TLRPC.ChannelParticipant) object).peer);
        if (object instanceof ContactsController.Contact) {
            TLRPC.User user = ((ContactsController.Contact) object).user;
            return user == null ? 0 : user.id;
        }
        return 0;
    }

    /** Maps visible member positions back to Telegram's original participant array. */
    public static ArrayList<Integer> memberIndices(TLRPC.ChatFull info, List<Integer> sorted) {
        ArrayList<Integer> indices = new ArrayList<>();
        if (info == null || info.participants == null) return indices;
        List<TLRPC.ChatParticipant> members = info.participants.participants;
        boolean ordered = sorted != null && sorted.size() == members.size();
        for (int i = 0; i < members.size(); i++) {
            int index = ordered ? sorted.get(i) : i;
            if (!excluded(members.get(index))) indices.add(index);
        }
        return indices;
    }

    public static boolean excluded(Object object) {
        return mode(userId(object)) == HIDDEN;
    }

    public static String label() {
        return LocaleController.getString(R.string.CG_HiddenUser);
    }

    /** Display-only user for cells with separate highlighted names, photos and status fields. */
    public static TLRPC.User displayUser(TLRPC.User user) {
        return user == null || mode(user.id) == VISIBLE ? user : maskedUser(user.id);
    }

    public static TLRPC.User maskedUser(long id) {
        TLRPC.User result = new TLRPC.TL_user();
        result.id = id;
        result.first_name = label();
        return result;
    }

    private static long peerId(TLRPC.Peer peer) {
        return peer == null ? 0 : peer.user_id;
    }

    private static int forwardMode(TLRPC.MessageFwdHeader fwd) {
        if (fwd == null) return VISIBLE;
        return Math.max(mode(peerId(fwd.from_id)), Math.max(mode(peerId(fwd.saved_from_id)), mode(peerId(fwd.saved_from_peer))));
    }

    public static int mentionMode(int account, TLRPC.MessageEntity entity, CharSequence text) {
        if (entity instanceof TLRPC.TL_messageEntityMentionName) {
            return mode(((TLRPC.TL_messageEntityMentionName) entity).user_id);
        }
        if (entity instanceof TLRPC.TL_inputMessageEntityMentionName) {
            TLRPC.InputUser user = ((TLRPC.TL_inputMessageEntityMentionName) entity).user_id;
            return user == null ? VISIBLE : mode(user.user_id);
        }
        if (entity instanceof TLRPC.TL_messageEntityTextUrl || entity instanceof TLRPC.TL_messageEntityUrl) {
            String url = entity.url;
            if (entity instanceof TLRPC.TL_messageEntityUrl && text != null && entity.offset >= 0
                    && entity.length > 0 && entity.offset <= text.length() - entity.length) {
                url = text.subSequence(entity.offset, entity.offset + entity.length).toString();
            }
            if (url == null) return VISIBLE;
            Matcher byId = USER_ID_LINK.matcher(url);
            if (byId.matches()) {
                try {
                    return mode(Long.parseLong(byId.group(1)));
                } catch (NumberFormatException ignored) {
                    return VISIBLE;
                }
            }
            Matcher byName = USER_LINK.matcher(url);
            return byName.matches() ? mode(userId(MessagesController.getInstance(account).getUser(byName.group(1)))) : VISIBLE;
        }
        if (entity instanceof TLRPC.TL_messageEntityMention && text != null && entity.offset >= 0
                && entity.length > 1 && entity.offset <= text.length() - entity.length && text.charAt(entity.offset) == '@') {
            String name = text.subSequence(entity.offset + 1, entity.offset + entity.length).toString();
            return mode(userId(MessagesController.getInstance(account).getUser(name)));
        }
        return VISIBLE;
    }

    private static int mentions(int account, List<TLRPC.MessageEntity> entities, CharSequence text) {
        int result = VISIBLE;
        if (entities != null) {
            for (TLRPC.MessageEntity entity : entities) {
                result = Math.max(result, mentionMode(account, entity, text));
            }
        }
        return result;
    }

    public static int authorMode(int account, TLRPC.Message msg) {
        if (!enabled() || msg == null) return VISIBLE;
        int result = Math.max(mode(peerId(msg.from_id)), dialogMode(account, MessageObject.getDialogId(msg)));
        result = Math.max(result, forwardMode(msg.fwd_from));
        result = Math.max(result, mode(msg.via_bot_id));
        if (msg.media instanceof TLRPC.TL_messageMediaContact) result = Math.max(result, mode(msg.media.user_id));
        if (msg.action instanceof TLRPC.TL_messageActionConferenceCall) {
            for (TLRPC.Peer participant : ((TLRPC.TL_messageActionConferenceCall) msg.action).other_participants) {
                result = Math.max(result, mode(peerId(participant)));
            }
        }
        if (msg.action != null) {
            result = Math.max(result, mode(msg.action.user_id));
            for (Long user : msg.action.users) result = Math.max(result, mode(user));
        }
        return result;
    }

    public static int messageMode(MessageObject object) {
        if (object == null || object.messageOwner == null || !enabled()) return VISIBLE;
        return messageMode(object.currentAccount, object.messageOwner,
                object.replyMessageObject == null ? object.messageOwner.replyMessage : object.replyMessageObject.messageOwner);
    }

    /** Search pages are filtered before Telegram creates their MessageObjects. */
    public static int messageMode(int account, TLRPC.Message msg, TLRPC.Message reply) {
        if (msg == null || !enabled()) return VISIBLE;
        int result = authorMode(account, msg);
        if (result == HIDDEN) return HIDDEN;
        if (reply != null) {
            result = Math.max(result, authorMode(account, reply));
            if (result == HIDDEN) return HIDDEN;
            result = Math.max(result, mentions(account, reply.entities, reply.message));
        }
        if (msg.reply_to != null) {
            result = Math.max(result, mode(peerId(msg.reply_to.reply_to_peer_id)));
            result = Math.max(result, mode(peerId(msg.reply_to.peer)));
            result = Math.max(result, forwardMode(msg.reply_to.reply_from));
            result = Math.max(result, mentions(account, msg.reply_to.quote_entities, msg.reply_to.quote_text));
        }
        return Math.max(result, mentions(account, msg.entities, msg.message));
    }

    /** One album shares a caption, a reply and one background across multiple rows. */
    public static int messageMode(MessageObject object, MessageObject.GroupedMessages album) {
        int result = messageMode(object);
        if (result == HIDDEN || album == null || !enabled()) return result;
        for (int i = 0; i < album.messages.size(); i++) {
            MessageObject part = album.messages.get(i);
            if (part != object) {
                result = Math.max(result, messageMode(part));
                if (result == HIDDEN) break;
            }
        }
        return result;
    }
}
