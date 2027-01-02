package xyz.devvydont.smprpg.smoketest

import io.papermc.paper.dialog.DialogResponseView
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.gui.base.MenuDialog
import xyz.devvydont.smprpg.gui.slayer.MenuSlayerQuest
import xyz.devvydont.smprpg.gui.slayer.MenuSlayerQuestConfirmDialog
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.SlayerService
import xyz.devvydont.smprpg.slayer.quest.SlayerClassification
import xyz.devvydont.smprpg.slayer.quest.SlayerType
import java.lang.reflect.Proxy

/** Slayer quests can only be started by players who can pay for them, one at a time. */
class SlayerTests {

    fun all() = listOf(
        questsChargeOnce(),
        questsNeedTheMoneyWhenConfirmed(),
        questsAreNotOfferedToPoorPlayers(),
    )

    private val economy get() = SMPRPG.getService(EconomyService::class.java)

    private fun questsChargeOnce() = SmokeTest("a slayer quest charges once and can't be replaced by another") {
        withPlayer("SlayerOne") { player ->
            economy.setMoney(player.bukkit, 10_000.0)
            confirm(player, TIER)
            val quest = questOf(player)
            expect(quest != null) { "the quest didn't start" }
            expectEquals(9_000L, economy.getMoney(player.bukkit), "the balance after starting")

            confirm(player, SlayerClassification.SHAMBLING_HORROR_2)
            expect(questOf(player) === quest) { "the first quest was replaced" }
            expectEquals(9_000L, economy.getMoney(player.bukkit), "the balance after starting again")
        }
    }

    private fun questsNeedTheMoneyWhenConfirmed() = SmokeTest("a slayer quest isn't free if the money is gone when confirming") {
        withPlayer("SlayerTwo") { player ->
            economy.setMoney(player.bukkit, 999.0)
            confirm(player, TIER)
            expectEquals(null, questOf(player), "the quest")
            expectEquals(999L, economy.getMoney(player.bukkit), "the balance")
        }
    }

    private fun questsAreNotOfferedToPoorPlayers() = SmokeTest("slayer bosses that cost too much don't open the confirmation") {
        withPlayer("SlayerThree") { player ->
            economy.setMoney(player.bukkit, 999.0)
            MenuSlayerQuest(player.bukkit, SlayerType.SHAMBLING_ABOMINATION).openMenu()
            yield(MENU_TICKS)
            player.leftClick(FIRST_TIER_SLOT)
            yield(MENU_TICKS)
            expect(player.menu.getItem(FIRST_TIER_SLOT) != null) { "the slayer menu closed" }
            expectEquals(null, questOf(player), "the quest")
        }
    }

    /** Quests last until the player leaves, so each check has its own player. */
    private suspend fun SequenceScope<Long>.withPlayer(name: String, test: suspend SequenceScope<Long>.(TestPlayer) -> Unit) {
        val player = TestPlayer.join(name).also { it.reset(); it.tick() }
        try {
            test(player)
        } finally {
            player.quit()
        }
    }

    /** Presses the confirm button. The simulated player has no client that could show the dialog. */
    private fun confirm(player: TestPlayer, tier: SlayerClassification) {
        val dialog = MenuSlayerQuestConfirmDialog(player.bukkit, null, tier)
        val response = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(DialogResponseView::class.java)) { _, _, _ -> null }
        MenuDialog::class.java.getDeclaredMethod("onConfirm", DialogResponseView::class.java)
            .also { it.isAccessible = true }
            .invoke(dialog, response)
    }

    private fun questOf(player: TestPlayer) = SMPRPG.getService(SlayerService::class.java).getQuest(player.bukkit)

    private companion object {
        val TIER = SlayerClassification.SHAMBLING_HORROR_1
        const val FIRST_TIER_SLOT = 11
    }
}
