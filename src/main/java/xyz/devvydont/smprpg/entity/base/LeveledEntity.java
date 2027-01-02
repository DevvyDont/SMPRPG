package xyz.devvydont.smprpg.entity.base;

import kr.toxicity.model.api.bone.BoneName;
import kr.toxicity.model.api.tracker.EntityTracker;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import xyz.devvydont.smprpg.SMPRPG;
import xyz.devvydont.smprpg.attribute.AttributeWrapper;
import xyz.devvydont.smprpg.damage.DamageFormulas;
import xyz.devvydont.smprpg.entity.EntityGlobals;
import xyz.devvydont.smprpg.entity.MobType;
import xyz.devvydont.smprpg.entity.components.EntityConfiguration;
import xyz.devvydont.smprpg.services.AttributeService;
import xyz.devvydont.smprpg.services.EntityService;
import xyz.devvydont.smprpg.skills.SkillType;
import xyz.devvydont.smprpg.skills.utils.SkillExperienceReward;
import xyz.devvydont.smprpg.util.formatting.ComponentUtils;
import xyz.devvydont.smprpg.util.formatting.MinecraftStringUtils;
import xyz.devvydont.smprpg.util.formatting.Symbols;
import xyz.devvydont.smprpg.util.items.LootDrop;
import xyz.devvydont.smprpg.util.items.LootSource;
import xyz.devvydont.smprpg.util.persistence.KeyStore;

import java.util.*;

public abstract class LeveledEntity<T extends Entity> implements LootSource {

    protected final SMPRPG _plugin;
    protected final T _entity;
    public ArrayList<MobType> mobTypes = new ArrayList<>();
    public EntityTracker entityTracker = null;

    protected EntityConfiguration _config = EntityConfiguration.DEFAULT;

    public LeveledEntity(Entity entity) {
        this._plugin =  SMPRPG.getPlugin();
        this._entity = (T) entity;
    }

    /**
     * Invincibility ticks are essentially how many ticks an entity is invulnerable for when taking damage.
     * Setting this to lower values allows entities to be hit at a much quicker rate.
     *
     * @return the amount of ticks to be invulnerable for when taking damage
     */
    public abstract int getInvincibilityTicks();

    /**
     * Class keys are the persistent data that we store on entities so that we can associate a Minecraft entity with
     * a class in our plugin. Gets the class key to store on an entity to persist entity types
     *
     * @return This entity's class key
     */
    public abstract String getClassKey();

    /**
     * Gets the default Minecraft entity type to associate with this class when initially spawning one.
     * This can be anything except a Player
     *
     * @return The vanilla Minecraft entity type to default to when spawning this entity
     */
    public abstract EntityType getDefaultEntityType();


    /**
     * Gets the entity name to display in the name tag.
     *
     * @return A string representing this entity's name.
     */
    public abstract String getEntityName();

    /**
     * Using getLevel(), set this entity's attributes
     */
    public abstract void updateAttributes();

    /**
     * Attaches this wrapper to its entity. {@link EntityService} calls this once, right after creating the wrapper.
     * <p>
     * Entities are wrapped both when they spawn and every time they load. Only a new entity starts with full health; one
     * that loads keeps the level and health it was saved with.
     */
    public final void attach() {
        var isNew = isNew();
        setup();
        if (!isNew)
            return;

        onFirstSpawn();
        heal();
    }

    /**
     * Whether this entity has never been set up before. Every entity we set up is saved with its level.
     * @return true if the entity just spawned, false if it was loaded.
     */
    protected boolean isNew() {
        return getSavedLevel() == null;
    }

    /**
     * Called once in the life of an entity, after its first setup. Anything random belongs here, because {@link #setup()}
     * also runs every time the entity loads.
     */
    protected void onFirstSpawn() {
    }

    /**
     * Setup this entity. This runs when the entity spawns and again every time it loads, so it must lead to the same
     * result each time. Use {@link #onFirstSpawn()} for anything that should only happen once.
     */
    protected void setup() {

        // Tag this entity class so we can construct it later.
        this.applyPersistentEntityClassTag();
        this.initializeStats();

        // Update the nametag.
        this.dimNametag();
        this.updateNametag();
        if (_entity instanceof LivingEntity living)
            living.setMaximumNoDamageTicks(this.getInvincibilityTicks());
    }

    /**
     * Gives this entity the level it was saved with, or an initial one if it is new, along with the stats for that level.
     */
    protected void initializeStats() {
        var savedLevel = getSavedLevel();
        this.setLevel(savedLevel != null ? savedLevel : getInitialLevel());

        // If this entity is tamed by a player, scale them to their owner. Keeps its level while the owner is away.
        if (_entity instanceof Tameable tameable && tameable.getOwnerUniqueId() != null)
            this.copyLevel(Bukkit.getEntity(tameable.getOwnerUniqueId()));
    }

    /**
     * Decides the level of an entity that just spawned.
     * @return The level to start with.
     */
    protected int getInitialLevel() {
        return getDefaultConfiguration().getBaseLevel();
    }

    /**
     * Called when this wrapper instance is being detached from the entity. This can either be due to chunk unloading,
     * the entity dying, or being transformed into another entity.
     */
    public void cleanup() {
    }

    /**
     * Spigot API hack to mimic the sneaking nametag behavior of players but on normal entities. This allows us
     * to effectively "turn off" the wallhacks you get by seeing entity nametags in caves below the world.
     */
    public void dimNametag() {
        _entity.setSneaking(true);
    }

    /**
     * Used to reverse the Spigot API hack of dimming nametags. Sets the nametag back to its default state of showing
     * like a normal nametag.
     */
    public void brightenNametag() {
        _entity.setSneaking(false);
    }

    public abstract EntityConfiguration getDefaultConfiguration();

    /**
     * Gets the entity instance this wrapper is attached to.
     * @return The entity.
     */
    public T getEntity() {
        return _entity;
    }

    public EntityConfiguration getConfiguration() {
        return _config;
    }

    /**
     * Changes the level and stats of this entity. It keeps the same share of its health.
     * @param config The new level and stats.
     */
    public void setConfiguration(EntityConfiguration config) {
        this._config = config;
        this.saveLevel(config.getBaseLevel());
        this.keepHealthPercentage(this::updateAttributes);
        this.updateNametag();
    }

    private void keepHealthPercentage(Runnable change) {
        var maxHealth = _entity instanceof LivingEntity living ? living.getAttribute(Attribute.MAX_HEALTH) : null;
        if (maxHealth == null) {
            change.run();
            return;
        }

        // Lowering max health also lowers health, so both have to be read before the change.
        var living = (LivingEntity) _entity;
        var oldMaxHealth = maxHealth.getValue();
        var percentage = living.getHealth() / oldMaxHealth;
        change.run();

        var newMaxHealth = maxHealth.getValue();
        if (newMaxHealth != oldMaxHealth && !living.isDead())
            living.setHealth(Math.min(newMaxHealth, newMaxHealth * percentage));
    }

    /**
     * Tags the attached entity with the class tag defined in this class so that in the event of a chunk unload
     * and/or server restart, we can re-associate this entity back with its proper custom wrapper instance.
     */
    public void applyPersistentEntityClassTag() {
        // Tag this entity with its class key so it can be found later
        _entity.getPersistentDataContainer().set(EntityService.getClassNamespacedKey(), PersistentDataType.STRING, getClassKey());
    }

    /**
     * Default behavior for determining a name color for the name portion in the nametag.
     * @return The color of the name portion of the nametag.
     */
    public TextColor getNameColor() {
        return switch (_entity) {
            case Boss ignored -> NamedTextColor.DARK_PURPLE;
            case Enemy ignored -> NamedTextColor.RED;
            case Tameable tameable when tameable.isTamed() -> NamedTextColor.AQUA;
            case Animals ignored -> NamedTextColor.DARK_GREEN;
            case null, default -> NamedTextColor.WHITE;
        };
    }

    /**
     * Generates the bracketed power component to display in a nametag. This is usually the prefix
     * @return A Component of the current entity level
     */
    public Component getMobTypesComponent() {
        Component retVal = ComponentUtils.EMPTY;
        for (MobType type : mobTypes)
            retVal = retVal.append(ComponentUtils.create(type.getSymbol(), type.getSymbolColor()));
        return retVal;
    }

    /**
     * Generates the bracketed power component to display in a nametag. This is usually the prefix
     * @return A Component of the current entity level
     */
    public Component getPowerComponent() {
        return ComponentUtils.powerLevelPrefix(getLevel());
    }

    /**
     * Generates the name portion of a nametag.
     * @return A component representing the name portion of a nametag
     */
    public Component getNameComponent() {
        String assignedName = getAssignedName();
        if (assignedName != null)
            return ComponentUtils.create(assignedName, getNameColor(), TextDecoration.ITALIC);
        return ComponentUtils.create(getEntityName(), getNameColor());
    }

    /**
     * The name a player has given this entity using a name tag, or null if it has not been named. Italicizing this
     * name in the nametag is how we signify a mob has been given a custom name.
     * @return The player-assigned name, or null if there isn't one.
     */
    @Nullable
    public String getAssignedName() {
        String assignedName = _entity.getPersistentDataContainer().get(KeyStore.ASSIGNED_NAME, PersistentDataType.STRING);
        if (assignedName == null || assignedName.isBlank())
            return null;
        return assignedName;
    }

    /**
     * Generates the health portion of a nametag based on the current health state of the entity.
     * @return A component representing the health of the entity
     */
    public Component getHealthComponent() {

        int hp;
        if (getTotalHp() <= 0)
            hp = 0;
        else if (getTotalHp() > 0 && getTotalHp() < 1)
            hp = 1;
        else
            hp = (int) Math.ceil(getTotalHp());

        var maxHp = (int) Math.ceil(getMaxHp());

        var hpTextColor = EntityGlobals.getChatColorFromHealth(getTotalHp(), getMaxHp());

        return ComponentUtils.merge(
            ComponentUtils.create(MinecraftStringUtils.formatNumber(hp), hpTextColor),
            ComponentUtils.create("/"),
            ComponentUtils.create(MinecraftStringUtils.formatNumber(maxHp), NamedTextColor.GREEN),
            ComponentUtils.create(Symbols.HEART, NamedTextColor.DARK_RED)
        );
    }

    /**
     * Returns the full component to render for this entity's nametag. Shows their power level, their name, and their
     * current health state.
     * @return A component to use as a name tag.
     */
    public Component getFullComponent() {
        return ComponentUtils.merge(
                getPowerComponent(), ComponentUtils.create(" "),
                getMobTypesComponent(), ComponentUtils.create(" "),
                getNameComponent(), ComponentUtils.create(" "),
                getHealthComponent()
        );
    }

    /**
     * Default nametag behavior. Displays as [✦3] Zombie 100/100❤
     */
    public void updateNametag() {

        // Don't show animals that are lvl 10 or lower unless they are missing HP. Helps FPS with large animal farms.
        // A player-assigned name always shows, otherwise naming a low level animal would appear to do nothing.
        if (this._entity instanceof Animals && getAssignedName() == null)
            if (this.getLevel() <= 10 && this.getHealthPercentage() >= 1.0) {
                _entity.setCustomNameVisible(false);
                return;
            }

        _entity.setCustomNameVisible(true);
        _entity.customName(this.getFullComponent());
        if (entityTracker != null) {
            entityTracker.bone(BoneName.of("ptag_name"))
                    .getNametag()
                    .component(_entity.customName());
        }
    }

    /**
     * Absorption health is calculated as 5% of max HP per absorption hit point
     * @return The current absorption health.
     */
    public double getAbsorptionHealth() {
        if (_entity instanceof LivingEntity living)
            return living.getAbsorptionAmount() * getHalfHeartValue();
        return 0;
    }

    /**
     * Converts absorption health to what it should be when setting it on the player
     *
     * @return
     */
    public void setAbsorptionHealth(double amount) {
        if (_entity instanceof LivingEntity living)
            living.setAbsorptionAmount(amount / getHalfHeartValue());
    }

    public void addAbsorptionHealth(double amount) {
        double hp = getAbsorptionHealth();
        hp += amount;
        if (hp <= 0)
            hp = 0;
        setAbsorptionHealth(hp);
    }

    /**
     * Gets this entity's health. This does not factor in absorption health, for TOTAL health use getTotalHp()
     * @return a double representing the entity's health
     */
    public double getHp() {
        if (_entity instanceof LivingEntity living)
            return living.getHealth();
        return 0;
    }

    /**
     * Get this entity's total health. This includes absorption health.
     * @return a double representing the entity's total amount of health
     */
    public double getTotalHp() {
        if (_entity instanceof LivingEntity living)
            return living.getHealth() + getAbsorptionHealth();
        return 0;
    }

    /**
     * Gets the entity's max health.
     * @return a double representing this entity's max health
     */
    public double getMaxHp() {
        if (_entity instanceof LivingEntity living)
            return living.getAttribute(Attribute.MAX_HEALTH).getValue();
        return 1;
    }

    /**
     * Calculates how much a "half heart" is for this entity. Things such as environmental damage/explosions need
     * to factor in a portion of max HP since health numbers can get pretty high
     *
     * @return
     */
    public double getHalfHeartValue() {
        return getMaxHp() / 20.0;
    }

    /**
     * Some entities can regenerate health in certain circumstances. Depending on the reason, we should adjust how
     * much health to regenerate while using the half heart value of this entity in most circumstances.
     *
     * @param reason The reason why this entity is regenerating health
     * @return How much health should be regenerated
     */
    public double getRegenerationAmount(EntityRegainHealthEvent.RegainReason reason) {

        // Regeneration is almost always based on their half heart value as a base.
        var amount = this.getHalfHeartValue();

        // Only living entities can do an attribute check.
        if (!(this._entity instanceof LivingEntity living))
            return amount;

        // Check if they have the regeneration attribute. If they don't, no biggie, just assume half heart.
        var regeneration = AttributeService.getInstance().getAttribute(living, AttributeWrapper.REGENERATION);
        if (regeneration == null)
            return amount;

        // Regeneration is a number representing the percentage of efficiency of regeneration. 100 = no change. 200 = double. 0 = nothing, etc.
        var multiplier = regeneration.getValue() / 100.0;
        return amount * multiplier;
    }

    /**
     * The level this entity was saved with.
     * @return The level, or null if this entity was never set up before.
     */
    @Nullable
    private Integer getSavedLevel() {
        return _entity.getPersistentDataContainer().get(EntityService.getLevelNamespacedKey(), PersistentDataType.INTEGER);
    }

    /**
     * Stores the level on the entity, so it still has it after loading again.
     * @param level The level to store.
     */
    protected void saveLevel(int level) {
        _entity.getPersistentDataContainer().set(EntityService.getLevelNamespacedKey(), PersistentDataType.INTEGER, level);
    }

    /**
     * Returns the level set to this entity. If not present, default to whatever the set default is.
     * @return an integer representing the current level of this entity
     */
    public int getLevel() {
        var savedLevel = getSavedLevel();
        return savedLevel != null ? savedLevel : this._config.getBaseLevel();
    }

    /**
     * Sets the level of this entity and scales its stats to match. The level is saved, so the entity has the same stats
     * when it loads again. Stats always scale from the default configuration, so rounding errors can't add up.
     * @param level The level to set the entity to
     */
    public void setLevel(int level) {
        var defaults = getDefaultConfiguration();
        this.setConfiguration(defaults.getBaseLevel() == level ? defaults : EntityConfiguration.scale(defaults, level));
    }

    /**
     * Given another entity, copy their level and scale stats accordingly.
     * If anything goes wrong, this fails silently.
     * @param entity Entity to copy.
     */
    public void copyLevel(@Nullable Entity entity) {
        if (!(entity instanceof LivingEntity))
            return;
        var other = SMPRPG.getService(EntityService.class).getEntityInstance(entity);
        this.setLevel(other.getLevel());
    }

    /**
     * Helper method to make it quicker to set the value of an attribute on an entity. Exception safe way to do this:
     *      entity.getAttribute(attribute).setBaseValue(value)
     * Also ensures that the entity will have the attribute registered to them if it is not already
     *
     * @param attribute The attribute to modify
     * @param value The value to set the base value of the attribute to
     */
    private void updateBaseAttribute(Attribute attribute, double value) {

        if (!(_entity instanceof LivingEntity living))
            return;

        AttributeInstance attrInstance = living.getAttribute(attribute);
        if (attrInstance == null) {
            living.registerAttribute(attribute);
            _plugin.getLogger().fine(String.format("Tried to set %s attribute on %s, does not have it", attribute.key().asMinimalString(), _entity.getName()));
            attrInstance = living.getAttribute(attribute);
        }

        if (attrInstance != null)
            attrInstance.setBaseValue(value);
    }

    /**
     * Helper method to make it quicker to set the value of an attribute on an entity.
     * Also ensures that the entity will have the attribute registered to them if it is not already
     * @param attribute The attribute to modify
     * @param value The value to set the base value of the attribute to
     */
    protected void updateBaseAttribute(AttributeWrapper attribute, double value) {

        // If this is a vanilla attribute, do it the vanilla way.
        if (attribute.isVanilla() && attribute.getWrappedAttribute() != null) {
            updateBaseAttribute(attribute.getWrappedAttribute(), value);
            return;
        }

        // Otherwise, do it the custom way. Only LivingEntity instances can have attributes.
        if (!(_entity instanceof LivingEntity target))
            return;

        // Retrieve the attribute, set the value, and apply the changes.
        var attrInstance = SMPRPG.getService(AttributeService.class).getOrCreateAttribute(target, attribute);
        attrInstance.setBaseValue(value);
        attrInstance.save(target, attribute);
    }

    /**
     * Helper method to heal the entity back to full HP.
     */
    public void heal() {

        if (!(_entity instanceof LivingEntity living))
            return;

        if (living.isDead())
            return;

        living.setHealth(getMaxHp());
        updateNametag();
    }

    /**
     * Calculates how much defense we have accumulated from effects. (Resistance potion effect)
     *
     * @return an integer of how much bonus defense this entity has. 0 if they don't have Resistance.
     */
    public int getDefenseFromEffects() {
        if (!(getEntity() instanceof LivingEntity living))
            return 0;

        PotionEffect resistance = living.getPotionEffect(PotionEffectType.RESISTANCE);
        if (resistance == null)
            return 0;

        int level = resistance.getAmplifier() + 1;
        return level * DamageFormulas.DEFENSE_PER_LEVEL_RESISTANCE;
    }

    /**
     * Retrieves the defense on this entity only based on gear that is equipped.
     *
     * @return an integer representing how much defense they have.
     */
    public double getBaseDefense() {

        if (!(getEntity() instanceof LivingEntity living))
            return 0;

        var defense = SMPRPG.getService(AttributeService.class).getAttribute(living, AttributeWrapper.DEFENSE);
        if (defense == null)
            return 0;

        return defense.getValue();
    }

    /**
     * Takes a look at the armor this entity is wearing and determines the defense of the items and effects we have.
     * @return an integer representing defense.
     */
    public int getDefense() {
        return Math.toIntExact(Math.round(getBaseDefense() + getDefenseFromEffects()));
    }

    public double getHealthPercentage() {
        return getHp() / getMaxHp();
    }

    public void setHealthPercentage(double percentage) {

        if (!(_entity instanceof LivingEntity living))
            return;

        if (living.isDead())
            return;

        living.setHealth(getMaxHp() * Math.max(0, Math.min(1.0, percentage)));
    }

    /**
     * How much should we multiply the skill experience for this enemy by?
     * @return A multiplier
     */
    public double getSkillExperienceMultiplier() {

        if (_entity instanceof Boss)
            return 20;

        else if (_entity instanceof Animals)
            return .25;

        else if (_entity instanceof Creature)
            return 1;

        else if (_entity instanceof Enemy)  // Seriously bukkit??
            return 1;

        return 0;
    }

    /**
     * Generate a mutable experience reward for killing this entity. This can safely be modified after calling without
     * the worry of stacking multiplication or add calls.
     * @return A fresh skill experience reward instance.
     */
    public SkillExperienceReward generateSkillExperienceReward() {
        return SkillExperienceReward.of(SkillType.COMBAT, (int) (getLevel() * getSkillExperienceMultiplier() * 2));
    }

    /**
     * How much experience should we drop as vanilla experience orbs?
     *
     * @return
     */
    public int getMinecraftExperienceDropped() {
        // return getLevel() * 3;
        return 0;
    }

    /**
     * Whether or not to consider vanilla drops on death
     *
     * @return
     */
    public boolean hasVanillaDrops() {
        return false;
    }

    /**
     * Returns a collection of loot drops for this entity. If null, assumes vanilla drop behavior.
     *
     * @return
     */
    @Nullable
    public Collection<@NotNull LootDrop> getItemDrops() {
        return null;
    }

    /**
     * Component that displays in chat when a rare drop is obtained
     *
     * @return
     */
    @Override
    public Component getAsComponent() {
        return ComponentUtils.create("defeating a(n) ").append(ComponentUtils.create(getEntityName(), NamedTextColor.RED));
    }

    /**
     * How much damage should be dealt to be considered for full loot/exp?
     *
     * @return
     */
    public double getDamageRatioRequirement() {
        return .5;
    }

    /**
     * Using the ratio requirement, calculate a number of exact damage we need to do
     *
     * @return
     */
    public int getDamageRequirement() {
        return (int) (getMaxHp() * getDamageRatioRequirement());
    }

}
