package uz.unnarsx.cherrygram.chats.ui;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.Paint;
import android.graphics.Color;

import org.telegram.ui.ActionBar.Theme;

public class MessageMenuReactionsGlass {

    private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color;

    public MessageMenuReactionsGlass(Theme.ResourcesProvider resourcesProvider) {
        color = Theme.getColor(Theme.key_actionBarDefaultSubmenuBackground, resourcesProvider);
    }

    public void draw(Canvas canvas, RectF rect, float radius, int alpha, boolean isWindow) {
        background.setColor(color);
        background.setAlpha(Color.alpha(color) * alpha / 255);
        canvas.drawRoundRect(rect, radius, radius, background);
    }
}
