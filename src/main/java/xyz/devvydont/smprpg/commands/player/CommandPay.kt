package xyz.devvydont.smprpg.commands.player

import com.mojang.brigadier.Command
import com.mojang.brigadier.arguments.LongArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.tree.LiteralCommandNode
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.command.brigadier.argument.ArgumentTypes
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.entity.Player
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.commands.ICommand
import xyz.devvydont.smprpg.extensions.getArg
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

/**
 * Lets players give some of their coins to another online player.
 */
class CommandPay : ICommand {

    override fun getRoot(): LiteralCommandNode<CommandSourceStack> {
        return Commands.literal("pay")
            .requires { it.sender is Player }
            .then(
                Commands.argument(RECIPIENT, ArgumentTypes.player())
                    .then(
                        Commands.argument(COINS, LongArgumentType.longArg(1))
                            .executes(this::execute)
                    )
            )
            .build()
    }

    private fun execute(ctx: CommandContext<CommandSourceStack>): Int {
        val sender = ctx.source.sender as? Player ?: return 0
        val recipient = ctx.getArg<PlayerSelectorArgumentResolver>(RECIPIENT).resolve(ctx.source).first()
        val coins = ctx.getArg<Long>(COINS)

        if (sender == recipient) {
            sender.sendMessage(ComponentUtils.error("You can't pay yourself!"))
            return 0
        }

        if (!SMPRPG.getService(EconomyService::class.java).transferMoney(sender, recipient, coins)) {
            sender.sendMessage(ComponentUtils.error("You can't send that many coins to ${recipient.name}!"))
            return 0
        }

        sender.sendMessage(ComponentUtils.success(ComponentUtils.merge(
            ComponentUtils.create("You sent "),
            ComponentUtils.create(EconomyService.formatMoney(coins), NamedTextColor.GOLD),
            ComponentUtils.create(" to ${recipient.name}!")
        )))
        recipient.sendMessage(ComponentUtils.success(ComponentUtils.merge(
            ComponentUtils.create("${sender.name} sent you "),
            ComponentUtils.create(EconomyService.formatMoney(coins), NamedTextColor.GOLD),
            ComponentUtils.create("!")
        )))
        return Command.SINGLE_SUCCESS
    }

    private companion object {
        const val RECIPIENT = "player"
        const val COINS = "coins"
    }
}
