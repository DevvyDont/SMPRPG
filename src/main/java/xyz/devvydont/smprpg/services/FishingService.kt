package xyz.devvydont.smprpg.services

import org.bukkit.Bukkit
import xyz.devvydont.smprpg.fishing.listeners.FishingAnnouncementListeners
import xyz.devvydont.smprpg.fishing.listeners.FishingBehaviorListeners
import xyz.devvydont.smprpg.fishing.listeners.FishingGalleryListener
import xyz.devvydont.smprpg.fishing.tasks.FishingWeatherBonusTask
import xyz.devvydont.smprpg.lifecycle.Lifecycle
import xyz.devvydont.smprpg.util.time.TickTime

class FishingService : IService {

    override fun setup(lifecycle: Lifecycle) {
        lifecycle.listen(FishingBehaviorListeners(), FishingGalleryListener(), FishingAnnouncementListeners())

        // Rain and thunderstorms change how fast players fish, depending on where they stand.
        lifecycle.onClose { Bukkit.getOnlinePlayers().forEach(FishingWeatherBonusTask::removeBonuses) }
        lifecycle.every(TickTime.seconds(5), action = FishingWeatherBonusTask())
    }
}
