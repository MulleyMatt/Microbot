package net.runelite.client.plugins.microbot.mortimerslayer;

import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifier;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.MortimerModifierType;
import net.runelite.client.plugins.microbot.mortimerslayer.MortimerModels.OfferedTaskChoice;
import net.runelite.client.util.Text;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resilient scanner for Mortimer's Slayer Task Choice widget (InterfaceID.SLAYER_TASK_CHOICE = 236).
 * Computes row card bounds for direct highlights and parses amounts/modifiers as a fallback
 * when varbits are unavailable or zero.
 */
public final class MortimerWidgetScanner
{
    private static final Pattern AMOUNT_PATTERN = Pattern.compile("Amount:\\s*(\\d+)\\s*to\\s*(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern POINTS_PATTERN = Pattern.compile("([+-]?\\d+)\\s*Slayer\\s*points?", Pattern.CASE_INSENSITIVE);
    private static final Pattern QTY_PATTERN = Pattern.compile("([+-]\\d+)\\s*(?:tasks?|kills?|monsters?|quantity)", Pattern.CASE_INSENSITIVE);
    private static final Pattern XP_PCT_PATTERN = Pattern.compile("([+-]?\\d+)%.*?(?:Slayer\\s*XP|XP|experience)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SUPERIOR_PCT_PATTERN = Pattern.compile("([+-]?\\d+)%.*?(?:superior)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLUE_PCT_PATTERN = Pattern.compile("([+-]?\\d+)%.*?(?:clue)", Pattern.CASE_INSENSITIVE);

    private MortimerWidgetScanner()
    {
    }

    public static List<OfferedTaskChoice> scanAndMerge(
            Widget contentWidget,
            Widget frameWidget,
            List<OfferedTaskChoice> varbitChoices)
    {
        List<Widget> allWidgets = new ArrayList<>();
        collectWidgets(contentWidget, allWidgets);

        Rectangle contentBounds = getValidBounds(contentWidget);
        if (contentBounds == null)
        {
            contentBounds = getValidBounds(frameWidget);
        }

        List<TitleHit> titles = new ArrayList<>();
        List<TextWidget> textWidgets = new ArrayList<>();
        List<Rectangle> rowContainers = new ArrayList<>();

        for (Widget w : allWidgets)
        {
            Rectangle b = getValidBounds(w);
            if (b == null)
            {
                continue;
            }
            if (contentBounds != null && b.width >= contentBounds.width * 0.65
                    && b.height >= 40 && b.height < contentBounds.height * 0.55)
            {
                rowContainers.add(b);
            }

            String rawText = w.getText();
            if (rawText == null || rawText.trim().isEmpty())
            {
                continue;
            }
            String clean = cleanText(rawText);
            if (clean.isEmpty())
            {
                continue;
            }
            textWidgets.add(new TextWidget(w, clean, b));
            MortimerTask matched = MortimerTask.fromName(clean);
            if (matched != null)
            {
                titles.add(new TitleHit(matched, b, clean));
            }
        }

        titles.sort(Comparator.comparingInt(t -> t.bounds.y));
        // Deduplicate same-task duplicate text widgets at nearly identical Y coordinates
        List<TitleHit> uniqueTitles = new ArrayList<>();
        for (TitleHit hit : titles)
        {
            boolean duplicate = false;
            for (TitleHit existing : uniqueTitles)
            {
                if (existing.task == hit.task && Math.abs(existing.bounds.y - hit.bounds.y) < 16)
                {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate)
            {
                uniqueTitles.add(hit);
            }
        }

        List<OfferedTaskChoice> parsedFromWidget = new ArrayList<>();
        for (int i = 0; i < uniqueTitles.size(); i++)
        {
            TitleHit hit = uniqueTitles.get(i);
            Rectangle nextTitleBounds = (i + 1 < uniqueTitles.size()) ? uniqueTitles.get(i + 1).bounds : null;
            Rectangle cardBounds = resolveCardBounds(hit.bounds, nextTitleBounds, rowContainers, contentBounds, uniqueTitles.size());

            int minAmt = hit.task.getBaseMinAmount();
            int maxAmt = hit.task.getBaseMaxAmount();
            MortimerModifier parsedMod = MortimerModifier.none();
            Rectangle buttonBounds = null;

            for (TextWidget tw : textWidgets)
            {
                if (cardBounds != null && !containsCenter(cardBounds, tw.bounds))
                {
                    continue;
                }
                Matcher amtMatcher = AMOUNT_PATTERN.matcher(tw.text);
                if (amtMatcher.find())
                {
                    minAmt = safeParseInt(amtMatcher.group(1), minAmt);
                    maxAmt = safeParseInt(amtMatcher.group(2), maxAmt);
                    continue;
                }
                MortimerModifier candidateMod = parseModifierText(tw.text);
                if (candidateMod != null && candidateMod.getType() != MortimerModifierType.NONE)
                {
                    parsedMod = candidateMod;
                    buttonBounds = tw.bounds;
                }
            }

            parsedFromWidget.add(OfferedTaskChoice.builder()
                    .slotIndex(i)
                    .task(hit.task)
                    .modifier(parsedMod)
                    .displayedMin(minAmt)
                    .displayedMax(maxAmt)
                    .cardBounds(cardBounds)
                    .titleBounds(hit.bounds)
                    .buttonBounds(buttonBounds)
                    .build());
        }

        if (varbitChoices == null || varbitChoices.isEmpty())
        {
            return parsedFromWidget;
        }

        List<OfferedTaskChoice> merged = new ArrayList<>(varbitChoices.size());
        for (int i = 0; i < varbitChoices.size(); i++)
        {
            OfferedTaskChoice vc = varbitChoices.get(i);
            OfferedTaskChoice match = findWidgetMatch(parsedFromWidget, vc.getTask(), i);
            if (match == null)
            {
                merged.add(vc);
                continue;
            }
            MortimerModifier finalMod = (vc.getModifier() != null && vc.getModifier().getType() != MortimerModifierType.NONE)
                    ? vc.getModifier()
                    : match.getModifier();
            int finalMin = match.getDisplayedMin() > 0 ? match.getDisplayedMin() : vc.getDisplayedMin();
            int finalMax = match.getDisplayedMax() > 0 ? match.getDisplayedMax() : vc.getDisplayedMax();

            merged.add(vc.toBuilder()
                    .modifier(finalMod)
                    .displayedMin(finalMin)
                    .displayedMax(finalMax)
                    .cardBounds(match.getCardBounds())
                    .titleBounds(match.getTitleBounds())
                    .buttonBounds(match.getButtonBounds())
                    .build());
        }
        return merged;
    }

    public static MortimerModifier parseModifierText(String rawText)
    {
        if (rawText == null || rawText.trim().isEmpty())
        {
            return null;
        }
        String text = cleanText(rawText);

        Matcher pts = POINTS_PATTERN.matcher(text);
        if (pts.find())
        {
            return MortimerModifier.builder()
                    .type(MortimerModifierType.POINTS)
                    .signedValue(safeParseInt(pts.group(1), 0))
                    .rawLabel(text)
                    .build();
        }
        Matcher sup = SUPERIOR_PCT_PATTERN.matcher(text);
        if (sup.find())
        {
            return MortimerModifier.builder()
                    .type(MortimerModifierType.SUPERIOR_CHANCE)
                    .signedValue(safeParseInt(sup.group(1), 0))
                    .rawLabel(text)
                    .build();
        }
        Matcher xp = XP_PCT_PATTERN.matcher(text);
        if (xp.find())
        {
            return MortimerModifier.builder()
                    .type(MortimerModifierType.XP_BOOST)
                    .signedValue(safeParseInt(xp.group(1), 0))
                    .rawLabel(text)
                    .build();
        }
        Matcher clue = CLUE_PCT_PATTERN.matcher(text);
        if (clue.find())
        {
            return MortimerModifier.builder()
                    .type(MortimerModifierType.CLUES)
                    .signedValue(safeParseInt(clue.group(1), 0))
                    .rawLabel(text)
                    .build();
        }
        Matcher qty = QTY_PATTERN.matcher(text);
        if (qty.find())
        {
            return MortimerModifier.builder()
                    .type(MortimerModifierType.QUANTITY)
                    .signedValue(safeParseInt(qty.group(1), 0))
                    .rawLabel(text)
                    .build();
        }
        return null;
    }

    public static int[] parseAmountRange(String rawText)
    {
        if (rawText == null || rawText.trim().isEmpty())
        {
            return null;
        }
        Matcher m = AMOUNT_PATTERN.matcher(cleanText(rawText));
        if (!m.find())
        {
            return null;
        }
        int min = safeParseInt(m.group(1), 0);
        int max = safeParseInt(m.group(2), min);
        if (min <= 0 || max < min)
        {
            return null;
        }
        return new int[]{min, max};
    }

    private static OfferedTaskChoice findWidgetMatch(
            List<OfferedTaskChoice> parsed,
            MortimerTask task,
            int fallbackIndex)
    {
        if (task != null)
        {
            for (OfferedTaskChoice p : parsed)
            {
                if (p.getTask() == task)
                {
                    return p;
                }
            }
        }
        if (fallbackIndex >= 0 && fallbackIndex < parsed.size() && parsed.size() > 0)
        {
            OfferedTaskChoice byIdx = parsed.get(fallbackIndex);
            if (task == null || byIdx.getTask() == null)
            {
                return byIdx;
            }
        }
        return null;
    }

    private static Rectangle resolveCardBounds(
            Rectangle titleBounds,
            Rectangle nextTitleBounds,
            List<Rectangle> rowContainers,
            Rectangle contentBounds,
            int totalChoices)
    {
        // Prefer the smallest enclosing row-container widget inside CONTENT.
        Rectangle bestContainer = null;
        long bestArea = Long.MAX_VALUE;
        for (Rectangle r : rowContainers)
        {
            if (containsCenter(r, titleBounds))
            {
                long area = (long) r.width * r.height;
                if (area < bestArea)
                {
                    bestArea = area;
                    bestContainer = r;
                }
            }
        }
        if (bestContainer != null)
        {
            return new Rectangle(bestContainer);
        }

        if (contentBounds == null)
        {
            return null;
        }

        int x = contentBounds.x + 6;
        int width = Math.max(80, contentBounds.width - 12);
        int y = Math.max(contentBounds.y + 4, titleBounds.y - 8);
        int divisor = Math.max(2, Math.min(3, totalChoices));
        int defaultHeight = Math.max(56, contentBounds.height / divisor - 6);
        int bottom;
        if (nextTitleBounds != null)
        {
            bottom = Math.min(contentBounds.y + contentBounds.height - 4, nextTitleBounds.y - 10);
        }
        else
        {
            bottom = Math.min(contentBounds.y + contentBounds.height - 4, y + defaultHeight);
        }
        int height = Math.max(48, bottom - y);
        return new Rectangle(x, y, width, height);
    }

    private static void collectWidgets(Widget root, List<Widget> out)
    {
        if (root == null || root.isHidden())
        {
            return;
        }
        out.add(root);
        collectArray(root.getDynamicChildren(), out);
        collectArray(root.getStaticChildren(), out);
        collectArray(root.getNestedChildren(), out);
    }

    private static void collectArray(Widget[] children, List<Widget> out)
    {
        if (children == null)
        {
            return;
        }
        for (Widget child : children)
        {
            collectWidgets(child, out);
        }
    }

    private static Rectangle getValidBounds(Widget w)
    {
        if (w == null || w.isHidden())
        {
            return null;
        }
        Rectangle b = w.getBounds();
        if (b == null || b.isEmpty() || b.width <= 0 || b.height <= 0)
        {
            return null;
        }
        return b;
    }

    private static boolean containsCenter(Rectangle outer, Rectangle inner)
    {
        int cx = inner.x + inner.width / 2;
        int cy = inner.y + inner.height / 2;
        return outer.contains(cx, cy);
    }

    private static String cleanText(String raw)
    {
        return Text.removeTags(raw).replace('\u00A0', ' ').trim().replaceAll("\\s+", " ");
    }

    private static int safeParseInt(String raw, int fallback)
    {
        if (raw == null)
        {
            return fallback;
        }
        try
        {
            return Integer.parseInt(raw.trim());
        }
        catch (NumberFormatException ignored)
        {
            return fallback;
        }
    }

    private static final class TitleHit
    {
        final MortimerTask task;
        final Rectangle bounds;
        final String text;

        TitleHit(MortimerTask task, Rectangle bounds, String text)
        {
            this.task = task;
            this.bounds = bounds;
            this.text = text;
        }
    }

    private static final class TextWidget
    {
        final Widget widget;
        final String text;
        final Rectangle bounds;

        TextWidget(Widget widget, String text, Rectangle bounds)
        {
            this.widget = widget;
            this.text = text;
            this.bounds = bounds;
        }
    }
}
