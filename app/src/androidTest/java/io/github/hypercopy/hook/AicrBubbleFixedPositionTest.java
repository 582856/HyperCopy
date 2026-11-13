package io.github.hypercopy.hook;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.FrameLayout;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import io.github.hypercopy.Config;

import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class AicrBubbleFixedPositionTest {
    @Test public void fixedLayoutDoesNotDriftAndDisablingRestoresNativeLayout() {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        String preferenceName = "copy_direct_fixed_position_test_" + System.nanoTime();
        SharedPreferences preferences = context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE);
        preferences.edit().putBoolean(Config.KEY_COPY_DIRECT_FIXED_POSITION, true)
            .putFloat(Config.KEY_COPY_DIRECT_LEFT_POSITION, 0.2f)
            .putFloat(Config.KEY_COPY_DIRECT_RIGHT_POSITION, 0.8f).commit();
        AicrBubbleGrip[] grip = new AicrBubbleGrip[1];
        FrameLayout[] container = new FrameLayout[1];
        View[] bubble = new View[1];
        try {
            instrumentation.runOnMainSync(() -> {
                container[0] = new FrameLayout(context);
                container[0].layout(0, 0, 1000, 1000);
                bubble[0] = new View(context);
                container[0].addView(bubble[0]);
                bubble[0].layout(0, 300, 100, 350);
                grip[0] = new AicrBubbleGrip(container[0], preferences, () -> {}, ignored -> {});
                for (int i = 0; i < 10; i++) {
                    grip[0].onLayout(List.of(bubble[0]), 8);
                    grip[0].onPreDraw();
                    assertEquals(760, bubble[0].getTop());
                }
                try {
                    var fraction = AicrBubbleGrip.class.getDeclaredField("leftFraction");
                    fraction.setAccessible(true);
                    fraction.setFloat(grip[0], 1f);
                    grip[0].onPreDraw();
                    assertEquals(190, bubble[0].getTop());
                    fraction.setFloat(grip[0], 0.5f);
                    grip[0].onPreDraw();
                    assertEquals(475, bubble[0].getTop());
                    fraction.setFloat(grip[0], 0f);
                    grip[0].onPreDraw();
                    assertEquals(760, bubble[0].getTop());
                } catch (ReflectiveOperationException exception) {
                    throw new AssertionError(exception);
                }
            });
            preferences.edit().putBoolean(Config.KEY_COPY_DIRECT_FIXED_POSITION, false).commit();
            instrumentation.waitForIdleSync();
            instrumentation.runOnMainSync(() -> {
                bubble[0].layout(0, 300, 100, 350);
                grip[0].onLayout(List.of(bubble[0]), 8);
                grip[0].onPreDraw();
                assertEquals(300, bubble[0].getTop());
            });
        } finally {
            instrumentation.runOnMainSync(() -> { if (grip[0] != null) grip[0].dispose(); });
            context.deleteSharedPreferences(preferenceName);
        }
    }
}
