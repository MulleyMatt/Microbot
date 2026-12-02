package net.runelite.client.plugins.microbot.mta;

import net.runelite.api.Client;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.helpercommon.HelperGrandExchangeFilterBar;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Injects a 1-click "MTA Diary Supplies" filter button into the Grand Exchange search bar
 * via {@link HelperGrandExchangeFilterBar}.
 */
@Singleton
public class MtaGrandExchangeInterface
{
	public static final String MTA_SEARCH_TAG = "mta-diary-supplies";

	private static final List<Integer> FALLBACK_SUPPLY_IDS = List.of(
		ItemID.COSMICRUNE,
		ItemID.SOULRUNE,
		ItemID.BLOODRUNE,
		ItemID.NATURERUNE,
		ItemID.LAWRUNE,
		ItemID.WATERRUNE,
		ItemID.MUD_BATTLESTAFF,
		ItemID.STAFF_OF_FIRE,
		ItemID.STAFF_OF_AIR,
		ItemID.SHARK,
		ItemID.ANGLERFISH,
		ItemID._4DOSESTAMINA,
		ItemID.RING_OF_DUELING_8,
		ItemID.BONES
	);

	private final HelperGrandExchangeFilterBar delegate;
	private Supplier<List<MtaSupplyCalculator.SupplyItem>> missingTradeableSupplier = Collections::emptyList;

	@Inject
	public MtaGrandExchangeInterface(
		Client client,
		ClientThread clientThread,
		MtaConfig config,
		ItemManager itemManager
	)
	{
		this.delegate = new HelperGrandExchangeFilterBar(
			client,
			clientThread,
			itemManager,
			MTA_SEARCH_TAG,
			"Filter MTA Diary Items",
			SpriteID.Staticons.MAGIC,
			() -> true,
			this::resolveSupplyIds
		);
		this.delegate.setActiveTitleSupplier(() -> {
			int runs = config.runsToPurchase();
			String runLabel = runs == 1 ? "1x" : runs + "x";
			return "MTA Diary Missing Supplies (" + runLabel + ")";
		});
	}

	private List<Integer> resolveSupplyIds()
	{
		List<Integer> missingIds = missingTradeableSupplier.get().stream()
			.map(MtaSupplyCalculator.SupplyItem::getItemId)
			.distinct()
			.collect(Collectors.toList());
		return missingIds.isEmpty() ? FALLBACK_SUPPLY_IDS : missingIds;
	}

	public void setMissingTradeableSupplier(Supplier<List<MtaSupplyCalculator.SupplyItem>> supplier)
	{
		this.missingTradeableSupplier = supplier != null ? supplier : Collections::emptyList;
	}

	public boolean isActive()
	{
		return delegate.isActive();
	}

	public void setActive(boolean active)
	{
		delegate.setActive(active);
	}

	public boolean isHidden()
	{
		return delegate.isHidden();
	}

	public boolean isAtGrandExchange()
	{
		return delegate.isAtGrandExchange();
	}

	public void init()
	{
		delegate.init();
	}

	public void destroy()
	{
		delegate.destroy();
	}

	public void closeOptions()
	{
		delegate.close();
	}

	public void activateTab()
	{
		delegate.activate();
	}

	public void onGrandExchangeSearched(GrandExchangeSearched event)
	{
		delegate.onGrandExchangeSearched(event);
	}

	public void refreshMissingTradeableItems()
	{
		delegate.refreshMissingTradeableIds();
	}
}
