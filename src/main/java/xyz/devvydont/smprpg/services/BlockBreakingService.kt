package xyz.devvydont.smprpg.services

import xyz.devvydont.smprpg.blockbreaking.BlockPropertiesRegistry
import xyz.devvydont.smprpg.blockbreaking.PacketManager
import xyz.devvydont.smprpg.lifecycle.Lifecycle

/** Replaces vanilla block breaking with our own mining speed. */
class BlockBreakingService : IService {

    override fun setup(lifecycle: Lifecycle) = lifecycle.listen(BlockPropertiesRegistry(), PacketManager())
}
