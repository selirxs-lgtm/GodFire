package com.godfire.game;

import android.content.Context;
import android.view.MotionEvent;
import android.widget.FrameLayout;

/** Layar pertandingan; mengenali ketukan 4 jari di mana pun. */
final class GameLayer extends FrameLayout {
    Runnable fourFingers;
    private boolean swallow;
    GameLayer(Context c) { super(c); }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (!swallow && action == MotionEvent.ACTION_POINTER_DOWN && e.getPointerCount() == 4) {
            MotionEvent cancel = MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL); // lepas tombol yang tersentuh tiga jari pertama
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            swallow = true;
            fourFingers.run();
        }
        if (swallow) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) swallow = false;
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
}
