package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.MenuAction;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.util.Text;

import java.awt.Rectangle;
import java.util.function.BiConsumer;

/**
 * Shared client-thread-safe {@link MenuAction#CC_OP} widget and inventory invoker for helper plugins.
 * Always routes invocations through {@link Microbot#doInvokeQuick(NewMenuEntry, Rectangle)} so the
 * player's real mouse cursor is never hijacked by natural mouse travel.
 */
public final class HelperClientInvoker
{
    private BiConsumer<NewMenuEntry, Rectangle> invokeAction = Microbot::doInvokeQuick;

    public void setInvokeActionForTest(BiConsumer<NewMenuEntry, Rectangle> invokeAction)
    {
        if (invokeAction != null)
        {
            this.invokeAction = invokeAction;
        }
    }

    /**
     * Resolves a {@link MenuAction#CC_OP} identifier for an inventory item action by checking
     * dynamic widget actions first ({@code index + 1}), then {@link ItemComposition#getInventoryActions()}
     * ({@code index + 2}), and falling back to {@code defaultIdentifier}.
     */
    public static int resolveInventoryCcOpIdentifier(
            String[] widgetActions,
            String[] compositionActions,
            String targetAction,
            int defaultIdentifier)
    {
        if (targetAction == null || targetAction.isEmpty())
        {
            return defaultIdentifier;
        }
        if (widgetActions != null)
        {
            for (int i = 0; i < widgetActions.length; i++)
            {
                String action = widgetActions[i];
                if (action != null && Text.removeTags(action).equalsIgnoreCase(targetAction))
                {
                    return i + 1;
                }
            }
        }
        if (compositionActions != null)
        {
            for (int i = 0; i < compositionActions.length; i++)
            {
                String action = compositionActions[i];
                if (action != null && Text.removeTags(action).equalsIgnoreCase(targetAction))
                {
                    return i + 2;
                }
            }
        }
        return defaultIdentifier;
    }

    /**
     * Returns visible non-empty bounds for {@code widget}, or a safe fallback rectangle.
     */
    public static Rectangle resolveWidgetBounds(Widget widget)
    {
        if (widget != null && !widget.isHidden())
        {
            Rectangle bounds = widget.getBounds();
            if (bounds != null && bounds.width > 0 && bounds.height > 0)
            {
                return bounds;
            }
        }
        return defaultBounds();
    }

    private static Rectangle defaultBounds()
    {
        return Microbot.getClient() != null
                ? Rs2UiHelper.getDefaultRectangle()
                : new Rectangle(1, 1, 1, 1);
    }

    /**
     * Invokes an inventory slot action directly via {@link MenuAction#CC_OP} on
     * {@link InterfaceID.Inventory#ITEMS} without switching tabs or sleeping.
     */
    public boolean invokeInventoryAction(
            Client client,
            int slot,
            int itemId,
            String option,
            String target,
            int defaultIdentifier)
    {
        if (slot < 0 || itemId <= 0 || option == null || option.isEmpty())
        {
            return false;
        }

        Widget invContainer = client != null ? client.getWidget(InterfaceID.Inventory.ITEMS) : null;
        Widget slotWidget = null;
        String[] widgetActions = null;
        if (invContainer != null)
        {
            Widget[] children = invContainer.getDynamicChildren();
            if (children != null && slot < children.length)
            {
                slotWidget = children[slot];
                if (slotWidget != null)
                {
                    widgetActions = slotWidget.getActions();
                }
            }
        }

        String[] compActions = null;
        if (client != null)
        {
            ItemComposition comp = client.getItemDefinition(itemId);
            if (comp != null)
            {
                compActions = comp.getInventoryActions();
            }
        }

        int identifier = resolveInventoryCcOpIdentifier(widgetActions, compActions, option, defaultIdentifier);
        Rectangle bounds = (invContainer != null && !invContainer.isHidden())
                ? resolveWidgetBounds(slotWidget)
                : defaultBounds();

        NewMenuEntry entry = new NewMenuEntry()
                .option(option)
                .target(target != null ? target : "")
                .identifier(identifier)
                .opcode(MenuAction.CC_OP.getId())
                .param0(slot)
                .param1(InterfaceID.Inventory.ITEMS)
                .itemId(itemId);

        invokeAction.accept(entry, bounds);
        return true;
    }

    /**
     * Casts a spell widget directly via {@link MenuAction#CC_OP} without switching tabs.
     */
    public boolean invokeSpellWidget(Client client, int componentId, String spellName)
    {
        String target = spellName != null && !spellName.isEmpty()
                ? "<col=00ff00>" + spellName + "</col>"
                : "";
        return invokeWidgetOp(client, componentId, 1, "Cast", target);
    }

    /**
     * Invokes a {@link MenuAction#CC_OP} action on a static widget component ({@code param0 = -1}).
     */
    public boolean invokeWidgetOp(
            Client client,
            int componentId,
            int identifier,
            String option,
            String target)
    {
        if (componentId <= 0 || option == null || option.isEmpty())
        {
            return false;
        }
        Widget widget = client != null ? client.getWidget(componentId) : null;
        Rectangle bounds = resolveWidgetBounds(widget);
        NewMenuEntry entry = new NewMenuEntry()
                .option(option)
                .target(target != null ? target : "")
                .identifier(identifier)
                .opcode(MenuAction.CC_OP.getId())
                .param0(-1)
                .param1(componentId)
                .itemId(-1);

        invokeAction.accept(entry, bounds);
        return true;
    }
}
