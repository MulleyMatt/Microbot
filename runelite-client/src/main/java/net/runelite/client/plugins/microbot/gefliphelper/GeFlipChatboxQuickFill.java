package net.runelite.client.plugins.microbot.gefliphelper;

import net.runelite.api.Client;
import net.runelite.api.FontID;
import net.runelite.api.SoundEffectID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.Keybind;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.ActiveGeOfferContext;
import net.runelite.client.plugins.microbot.gefliphelper.GeFlipModels.PromptKind;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.awt.event.KeyEvent;

/**
 * Displays a clickable and hotkey-triggered quick-fill prompt inside the native OSRS
 * Grand Exchange numeric chatbox prompt (MESLAYERMODE == 7).
 * The player still presses Enter and Confirm manually.
 */
@Singleton
public class GeFlipChatboxQuickFill
{
    public static final int NUMERIC_INPUT_MODE = 7;

    private static final int COLOR_DEFAULT = 0x00008B; // dark blue on parchment
    private static final int COLOR_HOVER = 0x0055AA;
    private static final int COLOR_FILLED = 0x006400; // dark green after fill

    private static final long KEY_TYPED_SUPPRESS_WINDOW_MS = 120L;

    private final Client client;
    private final ClientThread clientThread;
    private final GeFlipHelperConfig config;

    private Widget promptWidget;
    private int currentTargetValue;
    private int lastFilledValue;

    private volatile ActiveGeOfferContext cachedContext = ActiveGeOfferContext.empty();
    private volatile long suppressKeyTypedUntilMillis = 0L;
    private volatile char suppressedKeyChar = '\0';

    @Inject
    public GeFlipChatboxQuickFill(Client client, ClientThread clientThread, GeFlipHelperConfig config)
    {
        this.client = client;
        this.clientThread = clientThread;
        this.config = config;
    }

    public ActiveGeOfferContext getCachedContext()
    {
        return cachedContext;
    }

    public void setCachedContext(ActiveGeOfferContext context)
    {
        this.cachedContext = context != null ? context : ActiveGeOfferContext.empty();
    }

    /**
     * Client-thread update that creates, updates, or hides the quick-fill prompt widget
     * inside InterfaceID.Chatbox.MES_LAYER.
     */
    public void updateWidget(ActiveGeOfferContext context)
    {
        this.cachedContext = context != null ? context : ActiveGeOfferContext.empty();

        if (client == null || config == null || !config.enableChatboxQuickFill()
                || !this.cachedContext.isQuickFillReady()
                || this.cachedContext.getPromptTargetValue() <= 0)
        {
            lastFilledValue = 0;
            hideWidget();
            return;
        }

        Widget mesLayer = client.getWidget(InterfaceID.Chatbox.MES_LAYER);
        if (mesLayer == null || mesLayer.isHidden())
        {
            hideWidget();
            return;
        }

        int targetValue = this.cachedContext.getPromptTargetValue();
        if (targetValue != currentTargetValue)
        {
            currentTargetValue = targetValue;
            lastFilledValue = 0;
        }

        if (!isAttachedChild(mesLayer, promptWidget))
        {
            promptWidget = createPromptWidget(mesLayer);
        }

        String label;
        int textColor;
        if (lastFilledValue == targetValue)
        {
            label = "Filled " + GeFlipCalculator.formatGp(targetValue) + " - press Enter to apply";
            textColor = COLOR_FILLED;
        }
        else
        {
            String hotkeyText = formatHotkey(config.quickFillHotkey());
            String baseLabel = this.cachedContext.getPromptTargetLabel();
            if (baseLabel == null || baseLabel.isEmpty())
            {
                baseLabel = "Click or [" + hotkeyText + "] to fill " + GeFlipCalculator.formatGp(targetValue);
            }
            label = baseLabel;
            textColor = COLOR_DEFAULT;
        }

        promptWidget.setText(label);
        promptWidget.setTextColor(textColor);
        promptWidget.setHidden(false);
        promptWidget.revalidate();
    }

    /**
     * Writes targetValue into the active GE numeric chatbox prompt without pressing Enter.
     * Must be invoked on the client thread.
     */
    public boolean applyQuickFill(int targetValue)
    {
        if (client == null || targetValue <= 0)
        {
            return false;
        }
        if (client.getVarcIntValue(VarClientID.MESLAYERMODE) != NUMERIC_INPUT_MODE)
        {
            return false;
        }
        Widget inputWidget = client.getWidget(InterfaceID.Chatbox.MES_TEXT2);
        if (inputWidget == null || inputWidget.isHidden())
        {
            return false;
        }

        String val = Integer.toString(targetValue);
        client.setVarcStrValue(VarClientID.MESLAYERINPUT, val);
        inputWidget.setText(val + "*");
        inputWidget.revalidate();

        lastFilledValue = targetValue;
        currentTargetValue = targetValue;

        if (promptWidget != null)
        {
            promptWidget.setText("Filled " + GeFlipCalculator.formatGp(targetValue) + " - press Enter to apply");
            promptWidget.setTextColor(COLOR_FILLED);
            promptWidget.setHidden(false);
            promptWidget.revalidate();
        }

        client.playSoundEffect(SoundEffectID.UI_BOOP);
        return true;
    }

    /**
     * AWT KeyListener entry point (reads volatile snapshot only — zero client.* calls).
     */
    public void handleKeyPressed(KeyEvent e)
    {
        if (e == null || config == null || !config.enableChatboxQuickFill())
        {
            return;
        }
        ActiveGeOfferContext ctx = this.cachedContext;
        if (ctx == null || !ctx.isQuickFillReady() || ctx.getPromptTargetValue() <= 0)
        {
            return;
        }
        Keybind hotkey = config.quickFillHotkey();
        if (hotkey == null || !hotkey.matches(e))
        {
            return;
        }

        int targetValue = ctx.getPromptTargetValue();
        suppressedKeyChar = Character.toLowerCase(e.getKeyChar());
        suppressKeyTypedUntilMillis = System.currentTimeMillis() + KEY_TYPED_SUPPRESS_WINDOW_MS;
        e.consume();

        if (clientThread != null)
        {
            clientThread.invokeLater(() -> {
                applyQuickFill(targetValue);
            });
        }
    }

    /**
     * Consumes the paired keyTyped event right after a quick-fill hotkey press
     * so letters like e/k/m/b do not leak into the GE numeric input box.
     */
    public void handleKeyTyped(KeyEvent e)
    {
        if (e == null)
        {
            return;
        }
        long now = System.currentTimeMillis();
        if (now <= suppressKeyTypedUntilMillis)
        {
            char typed = Character.toLowerCase(e.getKeyChar());
            if (typed == suppressedKeyChar || suppressedKeyChar == '\0' || Character.isLetter(typed))
            {
                e.consume();
                suppressKeyTypedUntilMillis = 0L;
                suppressedKeyChar = '\0';
            }
        }
    }

    public PromptKind detectCurrentPromptKind()
    {
        if (client == null || client.getVarcIntValue(VarClientID.MESLAYERMODE) != NUMERIC_INPUT_MODE)
        {
            return PromptKind.NONE;
        }
        Widget promptTextWidget = client.getWidget(InterfaceID.Chatbox.MES_TEXT);
        if (promptTextWidget == null || promptTextWidget.isHidden())
        {
            return PromptKind.NONE;
        }
        return GeFlipCalculator.classifyPrompt(promptTextWidget.getText());
    }

    public void destroy()
    {
        currentTargetValue = 0;
        lastFilledValue = 0;
        suppressKeyTypedUntilMillis = 0L;
        suppressedKeyChar = '\0';
        cachedContext = ActiveGeOfferContext.empty();
        hideWidget();
        promptWidget = null;
    }

    private static boolean isAttachedChild(Widget parent, Widget child)
    {
        if (parent == null || child == null)
        {
            return false;
        }
        Widget[] children = parent.getDynamicChildren();
        if (children == null)
        {
            return false;
        }
        for (Widget existing : children)
        {
            if (existing == child)
            {
                return true;
            }
        }
        return false;
    }

    private void hideWidget()
    {
        if (promptWidget != null)
        {
            promptWidget.setHidden(true);
        }
    }

    private Widget createPromptWidget(Widget parent)
    {
        Widget widget = parent.createChild(-1, WidgetType.TEXT);
        widget.setOriginalX(0);
        widget.setOriginalY(88);
        widget.setOriginalWidth(479);
        widget.setOriginalHeight(20);
        widget.setXPositionMode(0);
        widget.setYPositionMode(0);
        widget.setFontId(FontID.PLAIN_12);
        widget.setTextColor(COLOR_DEFAULT);
        widget.setTextShadowed(false);
        widget.setXTextAlignment(WidgetTextAlignment.CENTER);
        widget.setYTextAlignment(WidgetTextAlignment.CENTER);
        widget.setHasListener(true);
        widget.setAction(1, "Quick-fill");
        widget.setOnOpListener((JavaScriptCallback) ev -> {
            int val = currentTargetValue;
            if (val > 0)
            {
                applyQuickFill(val);
            }
        });
        widget.setOnMouseOverListener((JavaScriptCallback) ev -> {
            if (promptWidget != null && lastFilledValue != currentTargetValue)
            {
                promptWidget.setTextColor(COLOR_HOVER);
            }
        });
        widget.setOnMouseLeaveListener((JavaScriptCallback) ev -> {
            if (promptWidget != null && lastFilledValue != currentTargetValue)
            {
                promptWidget.setTextColor(COLOR_DEFAULT);
            }
        });
        widget.setHidden(true);
        widget.revalidate();
        return widget;
    }

    public static String formatHotkey(Keybind keybind)
    {
        if (keybind == null || keybind.equals(Keybind.NOT_SET))
        {
            return "Unset";
        }
        return keybind.toString();
    }
}
