package xyz.devvydont.smprpg.entity.vanilla;

import org.bukkit.entity.Snowman;
import xyz.devvydont.smprpg.entity.MobType;
import xyz.devvydont.smprpg.entity.base.VanillaEntity;

public class LeveledSnowGolem extends VanillaEntity<Snowman> {

    public LeveledSnowGolem(Snowman entity) {
        super(entity);
    }

    @Override
    public void setup() {
        mobTypes.add(MobType.CONSTRUCT);
        mobTypes.add(MobType.ELEMENTAL);

        super.setup();
    }
}
