package com.voidcyan.client;

import com.voidcyan.client.mixin.accessor.OverlayTextureAccessor;
import com.voidcyan.client.module.ArrayListManager;
import com.voidcyan.client.module.AttackHudRenderer;
import com.voidcyan.client.module.BlockIndicatorManager;
import com.voidcyan.client.module.ChinaHatRenderer;
import com.voidcyan.client.module.CustomF3Manager;
import com.voidcyan.client.module.DeathInfoManager;
import com.voidcyan.client.module.DropPreventionManager;
import com.voidcyan.client.module.EnemyCrucialsHudRenderer;
import com.voidcyan.client.module.FpsGraphManager;
import com.voidcyan.client.module.HealthBarRenderer;
import com.voidcyan.client.module.HealthHeartsRenderer;
import com.voidcyan.client.module.HitboxRenderer;
import com.voidcyan.client.module.KeybindsHudRenderer;
import com.voidcyan.client.module.KeystrokesModes;
import com.voidcyan.client.module.LogoutSpotsManager;
import com.voidcyan.client.module.LowHealthAlarmManager;
import com.voidcyan.client.module.MmoArmorHudRenderer;
import com.voidcyan.client.module.MouseStrokesRenderer;
import com.voidcyan.client.module.Notification;
import com.voidcyan.client.module.PlayerTrailManager;
import com.voidcyan.client.module.PotWarningManager;
import com.voidcyan.client.module.PotionStatusRenderer;
import com.voidcyan.client.module.ServerInfoManager;
import com.voidcyan.client.module.StopwatchManager;
import com.voidcyan.client.module.StreakManager;
import com.voidcyan.client.module.TargetHudRenderer;
import com.voidcyan.client.module.TextHudRenderer;
import com.voidcyan.client.module.TntTimerRenderer;
import com.voidcyan.client.module.TotemTraceManager;
import com.voidcyan.client.module.NameTagItemsRenderer;
import com.voidcyan.client.module.WatermarkManager;
import com.voidcyan.client.module.WaypointRenderer;
import com.voidcyan.client.module.damagehearts.DamageHeartsModule;
import com.voidcyan.client.module.damagehearts.HeartRenderer;
import com.voidcyan.client.module.indicator.AttackIndicator;
import com.voidcyan.client.screen.AnimatedTexture;
import com.voidcyan.client.screen.ClickGuiScreen;
import com.voidcyan.client.screen.EditHudScreen;
import com.voidcyan.client.social.FriendManager;
import com.voidcyan.client.util.AlarmSoundManager;
import com.voidcyan.client.util.NameProtect;
import com.voidcyan.client.util.NoteManager;
import com.voidcyan.client.util.HudScale;
import com.voidcyan.client.util.WaypointManager;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStarted;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndWorldTick;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ModifyGame;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import com.voidcyan.client.module.ChatBubbleRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AfterEntities;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.biome.Biome;
import org.lwjgl.glfw.GLFW;

public class VoidCyanClient implements ClientModInitializer {
   public static Map<String, Integer> moduleKeybinds = new HashMap<>();
   private static Map<String, Boolean> moduleKeybindsWasPressed = new HashMap<>();
   // Texture Studio live preview: render-state instance -> canvas texture. Weak keys so
   // states drop out once the deferred GUI entity pass has drawn them.
   private static boolean guiKeyWasDown = false;
   public static int guiBgOpacity = 128;
   public static String guiBackgroundImagePath = "";
   public static boolean editGuiBgEnabled = false;
   public static boolean clickGuiBgEnabled = true;
   public static int primaryColorR = 0;
   public static int primaryColorG = 255;
   public static int primaryColorB = 255;
   public static int secondaryColorR = 255;
   public static int secondaryColorG = 0;
   public static int secondaryColorB = 255;
   public static boolean rgbChromaEnabled = false;
   public static String colorTheme = "Cyan";
   public static int rgbSpeed = 5;
   public static final String[] THEMES = new String[]{
      "Cyan", "Red", "OLED Black", "Rainbow", "White", "Pink", "Orange", "Blue", "Black", "Magenta", "Purple",
      "Lime", "Emerald", "Sunset", "Gold", "Rose", "Lavender", "Coral", "Ice Blue", "Mint", "Midnight"
   };
   public static int hudFpsLimit = 0;
   private static long lastHudUpdateTime = 0L;
   private static boolean configDirty = false;
   private static String cachedFpsText = "FPS: --";
   private static int cachedFps = -1;
   private static String cachedCoordsText = "XYZ: -- -- -- [-]";
   private static String[] cachedCoordsParts = {"--", "--", "--", "-"};
   private static int cachedCoordsWidth = 130;
   public static boolean isInvHudEnabled = true;
   public static boolean invHudTransparent = false;
   public static boolean isFpsCounterEnabled = false;
   public static boolean isCoordinatesEnabled = false;
   public static boolean isCpsEnabled = false;
   public static boolean isKeystrokesEnabled = false;
   public static boolean isCompassEnabled = false;
   public static boolean isTargetHudEnabled = false;
   public static boolean isStatsHudEnabled = true;
   public static boolean isFreelookEnabled = false;
   public static boolean isZoomEnabled = false;
   public static int zoomKey = 67;
   public static boolean zoomActive = false;
   public static boolean zoomKeyWasPressed = false;
   public static boolean zoomToggleMode = false;
   public static double zoomLevel = 2.0;
   public static double zoomScrollSensitivity = 1.0;
   public static double currentZoomMultiplier = 1.0;
   public static boolean zoomSmoothAnimation = true;
   public static float zoomAnimationSpeed = 0.15F;
   public static int freelookKey = 342;
   public static boolean freelookKeyWasPressed = false;
   private static boolean prevZoomActive = false;
   private static boolean comboResetKeyWasPressed = false;
   private static boolean targetHudResetKeyWasPressed = false;
   private static boolean prevFreelookActive = false;
   public static boolean freelookToggleMode = false;
   public static boolean freelookShowOwnNametag = false;
   public static boolean freelookActive = false;
   public static float freelookYaw = 0.0F;
   public static float freelookPitch = 0.0F;
   public static boolean freelookAutoContainer = false;
   public static boolean freelookAutoFollow = true;
   /** 3D player models in menus (emotes, cosmetics) are seen a little from above instead of straight on. */
   public static boolean tiltedGuis = false;
   /** True while freelook was switched on automatically by an open container (switched off again when it closes). */
   public static boolean freelookAuto = false;
   public static float freelookAutoBaseYaw = 0.0F;
   public static float freelookAutoBasePitch = 0.0F;
   public static Perspective preFreelookPerspective = Perspective.FIRST_PERSON;
   public static boolean isNickHiderEnabled = false;
   public static boolean isArmorStatusEnabled = false;
   public static int sessionKills = 0;
   public static int sessionDeaths = 0;
   public static int sessionCrystalDeaths = 0;
   public static int sessionPops = 0;
   public static int sessionCrystalKills = 0;
   public static int sessionAnchorKills = 0;
   public static int sessionClicks = 0;
   public static int sessionHits = 0;
   public static int sessionAttributeSwaps = 0;
   public static int allTimeAttributeSwaps = 0;
   public static int lastSelectedSlot = -1;
   public static long lastSlotSwapTime = 0L;
   public static double sessionDamage = 0.0;
   public static int sessionBlocksBroken = 0;
   public static int sessionBlocksPlaced = 0;
   public static int sessionCrystalsPlaced = 0;
   public static int sessionCrystalsBroken = 0;
   public static int sessionAnchorsPlaced = 0;
   public static int sessionAnchorsBlown = 0;
   public static int sessionAnchorsCharged = 0;
   public static long sessionPlayTimeTicks = 0L;
   /** All-time stats sealed against hand edits (see StatsSeal); the seal is saved as statsSeal. */
   private static final String[] SEALED_STATS = {
      "allTimeKills", "allTimeDeaths", "allTimeCrystalDeaths", "allTimePops", "allTimeCrystalKills", "allTimeAnchorKills", "allTimeClicks", "allTimeHits", "allTimeDamage", "allTimeBlocksBroken", "allTimeBlocksPlaced", "allTimeCrystalsPlaced", "allTimeCrystalsBroken", "allTimeAnchorsPlaced", "allTimeAnchorsBlown", "allTimeAnchorsCharged", "allTimePlayTimeTicks"
   };

   /** The sealed stats as they appear in the config, one per line. */
   private static String sealedStatsText(Properties props) {
      StringBuilder sb = new StringBuilder();
      for (String k : SEALED_STATS) sb.append(k).append('=').append(props.getProperty(k, "")).append('\n');
      return sb.toString();
   }

   public static int allTimeKills = 0;
   public static int allTimeDeaths = 0;
   public static int allTimeCrystalDeaths = 0;
   public static int allTimePops = 0;
   public static int allTimeCrystalKills = 0;
   public static int allTimeAnchorKills = 0;
   public static int allTimeClicks = 0;
   public static int allTimeHits = 0;
   public static double allTimeDamage = 0.0;
   public static int allTimeBlocksBroken = 0;
   public static int allTimeBlocksPlaced = 0;
   public static int allTimeCrystalsPlaced = 0;
   public static int allTimeCrystalsBroken = 0;
   public static int allTimeAnchorsPlaced = 0;
   public static int allTimeAnchorsBlown = 0;
   public static int allTimeAnchorsCharged = 0;
   public static long allTimePlayTimeTicks = 0L;
   public static final Set<Integer> damageCountedThisTick = new HashSet<>();
   public static Entity lastAttackedEntity = null;
   public static long lastAttackTime = 0L;
   public static long lastInteractTime = 0L;
   public static BlockPos lastInteractPos = null;
   private static boolean wasLocalPlayerDeadLastTick = false;
   private static int saveTicks = 0;
   public static boolean isCustomHitboxEnabled = false;
   public static boolean isCustomHitboxDynamic = false;
   public static boolean hitboxCornersOnly = false;
   public static float hitboxCornerLength = 0.25F;
   public static int hitboxRed = 255;
   public static int hitboxGreen = 0;
   public static int hitboxBlue = 0;
   public static float hitboxThickness = 2.0F;
   public static boolean hitboxShowCrystal = true;
   public static int crystalHitboxRed = 0;
   public static int crystalHitboxGreen = 200;
   public static int crystalHitboxBlue = 255;
   public static boolean isDamageHeartsEnabled = false;
   public static boolean isHealthIndicatorsEnabled = false;
   public static int healthIndicatorsMode = 0;
   public static int healthIndicatorsType = 0;
   public static boolean healthIndicatorsFuseAbsorption = true;
   public static int healthIndicatorsRange = 20;
   public static float targetIndicatorMaxReach = 64.0F;
   public static boolean targetIndicatorSpinning = true;
   public static float targetIndicatorSpinSpeed = 1.0F;
   public static boolean targetIndicatorHitReachOnly = false;
   public static boolean attackIndicatorEnabled = false;
   public static boolean attackIndicatorOnlyPlayers = false;
   public static boolean attackIndicatorAllowNonLiving = false;
   public static boolean antiBot = true;
   public static boolean attackIndicatorAlwaysActive = true;
   /** Attack Indicator: soft glow, red flash + pop on hits, lock-on / fade / glide animations. */
   public static boolean attackIndicatorGlow = true;
   public static boolean attackIndicatorHitFlash = true;
   public static boolean attackIndicatorSmooth = true;
   public static String attackIndicatorStyle = "LEGACY";
   /** Retired with the Attack Aura's "Player Aura" style (Attack Aura and Force Aura are separate modules); not saved. */
   public static int attackAuraForce = 0;
   public static float targetIndicatorLineThickness = 2.0F;
   public static float targetIndicatorLineLength = 1.0F;
   public static float targetIndicatorOpacity = 0.8F;
   public static String targetIndicatorColorMode = "RAINBOW";
   public static int targetIndicatorColor1 = 0xFF00F5FF;
   public static int targetIndicatorColor2 = 0xFF9B51E0;
   public static String targetIndicatorOrbType = "ORBS";
   public static int amethystFloatCount = 5;
   public static boolean amethystFloating = true;
   public static int orbCount = 3;
   public static boolean orbFloating = true;
   public static String targetIndicatorPosition = "MIDDLE";
   public static boolean isAttackHudEnabled = false;
   public static int attackHudMode = 0;
   public static int attackHudSize = 32;
   public static int attackHudX = 10;
   public static int attackHudY = 10;
   public static boolean isComboCounterEnabled = false;
   public static int comboCounterX = 10;
   public static int comboCounterY = 250;
   public static float comboCounterScale = 1.0F;
   public static int comboResetKeybind = 0;
   public static int currentCombo = 0;
   public static long lastComboHitTime = 0L;
   public static int comboTimeout = 2000;
   public static int comboVersion = 0;
   public static boolean isPingDisplayEnabled = false;
   public static int pingDisplayX = 10;
   public static int pingDisplayY = 280;
   public static float pingDisplayScale = 1.0F;
   public static boolean isActionBarEnabled = false;
   public static int actionBarWidth = 120;
   public static int sbCurMinX, sbCurMinY, sbCurMaxX, sbCurMaxY, sbMinX, sbMinY, sbMaxX, sbMaxY;
   public static boolean sbKnown = false;
   public static int actionBarX = 130;
   public static int actionBarY = 310;
   public static float actionBarScale = 1.0F;
   public static boolean isServerInfoEnabled = false;
   public static int serverInfoX = 10;
   public static int serverInfoY = 300;
   public static float serverInfoScale = 1.0F;
   public static boolean isHurtcamEnabled = true;
   public static boolean isPortalEnabled = true;
   public static boolean isPumpkinEnabled = true;
   public static boolean isWaterFogEnabled = true;
   public static boolean isFireEnabled = true;
   public static boolean isViewModelEnabled = false;
   public static boolean isCustomFovEnabled = false;
   public static int customFov = 110;
   public static boolean isMainHandViewModelEnabled = true;
   public static boolean isOffHandViewModelEnabled = true;
   public static VoidCyanClient.ViewModelSettings mainHandGlobal = new VoidCyanClient.ViewModelSettings();
   public static VoidCyanClient.ViewModelSettings offHandGlobal = new VoidCyanClient.ViewModelSettings();
   public static Map<String, VoidCyanClient.ViewModelSettings> mainHandItemOverrides = new HashMap<>();
   public static Map<String, VoidCyanClient.ViewModelSettings> offHandItemOverrides = new HashMap<>();
   public static boolean isItemAnimationsEnabled = false;
   public static int itemAnimationMode = 0;
   public static int itemAnimationSwingDuration = 100;
   public static float customSwingPitch = -20.0F;
   public static float customSwingYaw = -40.0F;
   public static float customSwingRoll = 20.0F;
   public static boolean isParticlesEnabled = true;
   public static boolean isExplosionParticlesEnabled = true;
   public static boolean isPotionParticlesEnabled = true;
   public static boolean isCriticalParticlesEnabled = true;
   public static boolean isDamageParticlesEnabled = true;
   public static OverlayTexture overlayTextureInstance = null;
   private static int hitColorEntityId = -1;
   private static long hitColorUntil = 0L;
   private static int totemPopColorEntityId = -1;
   private static long totemPopColorUntil = 0L;
   private static int damageColorEntityId = -1;
   private static long damageColorUntil = 0L;
   public static boolean isChatHeadsEnabled = false;
   public static boolean isShulkerPreviewEnabled = false;
   public static int shulkerPreviewKey = 340;
   /** Off: hovering a shulker shows what's inside; on: only while the Preview Key is held. */
   public static boolean shulkerPreviewNeedKey = true;
   public static int shulkerPreviewLockKey = 341;
   public static boolean isChatModuleEnabled = false;
   // Edit HUD Chat: chat position / size set in Edit HUD (y -1 = vanilla spot)
   public static boolean chatEditHud = false;
   public static int chatHudX = 2;
   public static int chatHudY = -1;
   public static float chatHudScale = 1.6F;
   public static boolean isChatUnlimitedHistoryEnabled = false;
   public static boolean isChatRangeFilterEnabled = false;
   public static int chatRangeFilterDistance = 64;
   public static boolean isChatBubblesEnabled = false;
   public static boolean isChatRepeatCompactEnabled = false;
   public static int chatRepeatCountColor = 11184810;
   public static boolean isHarmfulWordFilterEnabled = false;
   public static String harmfulWordsList = "";
   public static boolean isNotificationsEnabled = true;
   public static boolean isAppleSkinEnabled = false;
   public static boolean isNotificationsAnimEnabled = true;
   public static int guiAnimationDurationMs = 300;
   public static float clickGuiScale = 1.7F;
   public static int guiType = 0;
   public static int notificationsAnimDirection = 0;
   public static int notificationsX = 10;
   public static int notificationsY = 100;
   public static float notificationsScale = 1.0F;
   public static List<Notification> activeNotifications = new ArrayList<>();
   public static boolean isSpeedDisplayEnabled = false;
   public static int speedDisplayX = 10;
   public static int speedDisplayY = 320;
   public static float speedDisplayScale = 1.0F;
   public static boolean isBiomeDisplayEnabled = false;
   public static int biomeDisplayX = 10;
   public static int biomeDisplayY = 340;
   public static float biomeDisplayScale = 1.0F;
   public static boolean isEntityCounterEnabled = false;
   public static int entityCounterX = 10;
   public static int entityCounterY = 200;
   public static float entityCounterScale = 1.0F;
   public static boolean entityCounterCurrentChunkOnly = false;
   public static boolean entityCounterShowPlayers = true;
   public static boolean entityCounterShowHostile = true;
   public static boolean entityCounterShowAnimals = true;
   public static boolean entityCounterShowItems = true;
   public static boolean entityCounterShowTotal = true;
   public static boolean isDonutRegionsEnabled = false;
   public static int donutRegionsX = 10;
   public static int donutRegionsY = 10;
   public static float donutRegionsScale = 1.0F;
   public static boolean donutRegionsShowLegend = true;
   public static boolean donutRegionsShowCoords = true;
   public static boolean isIrlClockEnabled = false;
   public static boolean isIrlDateEnabled = false;
   public static boolean isIrlClock24Hour = false;
   public static int irlClockX = 10;
   public static int irlClockY = 360;
   public static float irlClockScale = 1.0F;
   public static boolean isTotemCounterEnabled = false;
   public static int totemCounterX = 10;
   public static int totemCounterY = 380;
   public static float totemCounterScale = 1.0F;
   public static boolean isArrayListEnabled = false;
   public static int arrayListSortMode = 0;
   public static int arrayListX = 10;
   public static int arrayListY = 50;
   public static float arrayListScale = 1.0F;
   public static boolean arrayListBackground = true;
   public static boolean isArrowCounterEnabled = false;
   public static int arrowCounterX = 10;
   public static int arrowCounterY = 400;
   public static float arrowCounterScale = 1.0F;
   public static boolean isReachDisplayEnabled = false;
   public static int reachDisplayX = 10;
   public static int reachDisplayY = 420;
   public static float reachDisplayScale = 1.0F;
   public static float lastReachDistance = 0.0F;
   public static long lastReachTime = 0L;
   public static boolean isPackDisplayEnabled = false;
   public static int packDisplayX = 10;
   public static int packDisplayY = 310;
   public static float packDisplayScale = 1.0F;
   public static boolean isBlockIndicatorEnabled = false;
   public static int blockIndicatorX = 10;
   public static int blockIndicatorY = 340;
   public static float blockIndicatorScale = 1.0F;
   public static boolean isCustomCrosshairEnabled = false;
   public static int crosshairStyle = 0;
   public static String crosshairPixels = "";
   /** Custom Crosshair: elytra icon and durability under the crosshair while gliding. */
   public static boolean crosshairElytra = true;
   public static int crosshairRed = 255;
   public static int crosshairGreen = 255;
   public static int crosshairBlue = 255;
   public static int crosshairAlpha = 255;
   public static int crosshairSize = 5;
   public static int crosshairThickness = 1;
   public static boolean crosshairDot = false;
   public static boolean isCustomF3Enabled = false;
   public static boolean isDeathInfoEnabled = false;
   public static boolean deathInfoShowOnScreen = true;
   public static int deathInfoX = 10;
   public static int deathInfoY = 370;
   public static float deathInfoScale = 1.0F;
   public static int lastDeathX = 0;
   public static int lastDeathY = 0;
   public static int lastDeathZ = 0;
   public static String lastDeathDimension = "";
   public static long lastDeathTime = 0L;
   public static boolean hasDeathInfo = false;
   public static boolean isWaypointsEnabled = false;
   // Waypoint display settings: apply to every waypoint, on top of each waypoint's own switches
   public static boolean waypointBeams = true;
   public static boolean waypointHighlight = true;
   public static boolean waypointAnimate = true;
   public static boolean waypointMarkers = true;
   public static boolean waypointArrows = true;
   public static boolean waypointNames = true;
   public static boolean waypointCoordsOnLook = true;
   /** HUD markers only for the waypoint you are looking at (fades in and out). */
   public static boolean waypointOnlyLook = true;
   /** Marker size in percent (50-200). */
   public static int waypointMarkerScale = 100;
   /** Beam width in percent (50-300). */
   public static int waypointBeamWidth = 100;
   /** Hide markers further than this many blocks; 0 = never. */
   public static int waypointMaxDistance = 0;
   public static boolean isTpsDisplayEnabled = false;
   public static int tpsDisplayX = 10;
   public static int tpsDisplayY = 400;
   public static float tpsDisplayScale = 1.0F;
   public static boolean isStopwatchEnabled = false;
   public static boolean stopwatchRunning = true;
   public static int stopwatchKey = -1;
   public static boolean stopwatchKeyWasPressed = false;
   public static int stopwatchX = 10;
   public static int stopwatchY = 50;
   public static float stopwatchScale = 1.0F;
   public static boolean stopwatchBackground = true;
   public static boolean isTextHudEnabled = false;
   public static String textHudString = "Custom Text";
   public static int textHudTextColor = -1;
   public static int textHudBgColor = 0;
   public static int textHudBgAlpha = 128;
   public static int textHudX = 10;
   public static int textHudY = 10;
   public static float textHudScale = 1.0F;
   public static boolean isWatermarkEnabled = true;
   public static int watermarkX = 10;
   public static int watermarkY = 10;
   public static float watermarkScale = 1.0F;
   public static boolean watermarkAnimatedColor = true;
   public static boolean watermarkUseThemeColor = true;
   public static int watermarkCustomColor = 16777215;
   public static int watermarkCorner = 1;
   public static int menuLogoCorner = 4;
   public static boolean isKeybindsDisplayEnabled = false;
   public static int keybindsHudX = 10;
   public static int keybindsHudY = 100;
   public static float keybindsHudScale = 1.0F;
   public static boolean isFpsGraphEnabled = false;
   public static int fpsGraphX = 10;
   public static int fpsGraphY = 50;
   public static float fpsGraphScale = 1.0F;
   public static boolean showFpsAvg = true;
   public static boolean showFpsMinMax = true;
   public static boolean showFps1Percent = true;
   public static boolean showFps01Percent = true;
   public static boolean fpsGraphBackground = true;
   public static boolean isTotemTraceEnabled = false;
   public static int totemTraceDuration = 10;
   public static int totemTraceColorRed = 0;
   public static int totemTraceColorGreen = 255;
   public static int totemTraceColorBlue = 0;
   public static int totemTraceColorAlpha = 255;
   public static boolean totemTraceShowColor = true;
   public static boolean totemTraceShowArmor = true;
   public static boolean totemTraceDetectSelf = true;
   public static boolean totemTraceDetectOthers = true;
   public static boolean isPlayerTrailEnabled = false;
   public static boolean playerTrailShowSelf = true;
   public static boolean playerTrailShowOthers = true;
   public static int playerTrailColor = 65280;
   public static int playerTrailColorR = 0;
   public static int playerTrailColorG = 255;
   public static int playerTrailColorB = 0;
   public static float playerTrailDuration = 5.0F;
   public static int playerTrailAnchor = 1;
   /** Which look the Player Trail uses (PlayerTrailManager.STYLES). */
   public static int playerTrailStyle = 0;
   /** Leave a gap instead of a line across ender pearls, /tp and other teleports. */
   public static boolean playerTrailHideTeleports = true;
   /** A jump this many blocks or more between two trail points counts as a teleport (other players). */
   public static int playerTrailTeleportDistance = 5;
   /** Start the trail over after a teleport instead of leaving a gap. */
   public static boolean playerTrailClearOnTeleport = false;
   public static long stopwatchStartedAt = 0L;
   public static long stopwatchElapsedMs = 0L;
   public static boolean isTntTimerEnabled = false;
   private static long lastTickTime = 0L;
   private static final ArrayDeque<Long> tickIntervals = new ArrayDeque<>();
   public static double currentTps = 20.0;
   public static boolean isTimeChangerEnabled = false;
   public static long customTime = 6000L;
   public static float attackIndicatorLiveTime = 3.0F;
   public static String attackIndicatorLegacyTexture = "LEGACY";
   public static int attackIndicatorLegacyRollSpeed = 70;
   public static int attackIndicatorLegacyScale = 60;
   public static float attackIndicatorTopkaRadius = 50.0F;
   public static float attackIndicatorTopkaSpeed = 30.0F;
   public static int invHudX = 10;
   public static int invHudY = 10;
   public static float invHudScale = 1.0F;
   public static int fpsCounterX = 10;
   public static int fpsCounterY = 35;
   public static float fpsCounterScale = 1.0F;
   public static int coordinatesX = 10;
   public static int coordinatesY = 60;
   public static float coordinatesScale = 1.0F;
   public static int cpsX = 10;
   public static int cpsY = 110;
   public static float cpsScale = 1.0F;
   public static int keystrokesX = 10;
   public static int keystrokesY = 135;
   public static float keystrokesScale = 1.0F;
   public static int keystrokesMode = 4;
   public static int compassX = 10;
   public static int compassY = 165;
   public static float compassScale = 1.0F;
   public static int armorStatusX = 10;
   public static int armorStatusY = 195;
   public static float armorStatusScale = 1.0F;
   public static int targetHudX = 150;
   public static int targetHudY = 150;
   public static float targetHudScale = 1.0F;
   public static int targetHudResetKeybind = 0;
   public static boolean targetHudMmoArmorDisplay = false;
   public static int targetHudMmoArmorX = 150;
   public static int targetHudMmoArmorY = 215;
   public static float targetHudMmoArmorScale = 1.0F;
   public static int statsHudX = 10;
   public static int statsHudY = 100;
   public static float statsHudScale = 1.0F;
   public static boolean statsHudShowKills = true;
   public static boolean statsHudShowDeaths = true;
   public static boolean statsHudShowKD = false;
   public static boolean statsHudShowPops = true;
   public static boolean statsHudShowClicks = false;
   public static boolean statsHudShowHits = false;
   public static boolean statsHudShowAttributeSwap = false;
   public static boolean statsHudShowAccuracy = true;
   public static boolean statsHudShowDamage = false;
   public static boolean statsHudShowBlocksBroken = false;
   public static boolean statsHudShowBlocksPlaced = false;
   public static boolean statsHudShowCrystalsPlaced = false;
   public static boolean statsHudShowCrystalsBroken = false;
   public static boolean statsHudShowAnchorsPlaced = false;
   public static boolean statsHudShowAnchorsBlown = false;
   public static boolean statsHudShowAnchorsCharged = false;
   public static boolean statsHudShowCrystalKills = false;
   public static boolean statsHudShowCrystalDeaths = false;
   public static boolean statsHudShowAnchors = true;
   public static boolean statsHudShowTime = true;
   public static int statsHudStatMode = 0;
   public static boolean statsHudShowInMultiplayer = true;
   public static boolean targetHudShowArmor = true;
   public static boolean targetHudShowArmorDurability = true;
   public static boolean targetHudShowEnemyCrucials = true;
   public static boolean targetHudShowEnemyPearls = true;
   public static boolean targetHudShowEnemyGapples = true;
   public static boolean targetHudShowEnemyCobwebs = true;
   public static boolean targetHudShowEnemyTotems = true;
   public static boolean targetHudShowEnemyPops = true;
   public static boolean targetHudShowEnemyWindCharges = false;
   public static boolean targetHudShowEnemyWindChargesUsed = false;
   public static boolean targetHudShowEnemyHealthPots = false;
   public static boolean targetHudStickyEnabled = true;
   public static int targetHudStickyDuration = 3;
   public static boolean targetHudAboveHead = false;
   public static float targetHudAboveHeadScale = 1.0F;
   public static int enemyCrucialsHudX = 320;
   public static int enemyCrucialsHudY = 150;
   public static float enemyCrucialsHudScale = 1.0F;
   public static boolean isPotionStatusEnabled = false;
   public static int potionStatusX = 10;
   public static int potionStatusY = 230;
   public static float potionStatusScale = 1.0F;
   public static int potionStatusOrientation = 0;
   public static boolean potionStatusShowDuration = true;
   public static boolean potionStatusShowAmplifier = true;
   public static int potionStatusStyle = 0;
   public static boolean disableHotbarLooping = false;
   public static boolean isFullbrightEnabled = false;
   public static boolean isBigItemsEnabled = false;
   public static boolean isItemPhysicsEnabled = false;
   public static float itemPhysicsRotationX = 90.0F;
   public static float itemPhysicsOffsetY = -0.1F;
   public static float itemPhysicsOffsetZ = -0.2F;
   public static boolean itemPhysicsFallFlips = true;
   public static int itemPhysicsFlipsPerBlock = 2;
   public static boolean isPlayerModelEnabled = false;
   /** 1.0 = the model is auto-fitted to player height (1.8 blocks); this multiplies on top. */
   public static float playerModelScale = 1.0F;
   public static String bigItemsItemIds = "minecraft:golden_apple";
   public static float bigItemsScale = 10.0F;
   public static boolean isLowHealthAlarmEnabled = false;
   public static boolean lowHealthAlarmSound = true;
   public static boolean lowHealthAlarmText = true;
   public static int lowHealthAlarmThreshold = 10;
   public static int lowHealthTotemThreshold = 1;
   public static int lowHealthAlarmX = 10;
   public static int lowHealthAlarmY = 10;
   public static float lowHealthAlarmScale = 1.0F;
   public static boolean lowHealthUseThemeColor = false;
   public static String lowHealthAlarmSoundFile = "Default Beep";
   public static boolean isKeyboardSoundsEnabled = false;
   public static boolean playerModelOthers = true;
   public static boolean playerModelHideArmor = false;
   public static boolean playerModelHideHeld = true;
   public static boolean isScoreboardEnabled = false;
   public static int scoreboardOffsetX = 0;
   public static int scoreboardOffsetY = 0;
   public static int scoreboardColor = -1;
   /** Size of the scoreboard (Edit HUD corner drag), around its top-left corner. */
   public static float scoreboardScale = 1.0F;
   /** Size of the player list (Tab), see TabListScaleMixin. */
   public static float tabListScale = 1.0F;
   public static String keyboardSoundsFile = "Default Beep";
   /** Keyboard Sounds: play on every key press (not only the Play Sound Key). */
   public static boolean keyboardSoundsEveryKey = true;
   public static int keyboardSoundsVolume = 70;
   /** Your sound files (the alarms folder), decoded once so typing fast doesn't lag. */
   private static final com.voidcyan.client.util.CustomSound KEY_SOUNDS = new com.voidcyan.client.util.CustomSound("alarms", "Pick a keyboard sound");

   /** A key went down anywhere (in game, in menus, in chat). */
   public static void onAnyKeyPressed() {
      if (isKeyboardSoundsEnabled && keyboardSoundsEveryKey) playKeyboardSound();
   }

   public static void playKeyboardSound() {
      MinecraftClient mc = MinecraftClient.getInstance();
      float vol = keyboardSoundsVolume / 100.0F;
      if (vol <= 0.0F) return;
      // A little pitch variation so fast typing doesn't sound like one repeated note
      float pitch = 0.94F + (float)Math.random() * 0.12F;
      java.io.File f = KEY_SOUNDS.file(keyboardSoundsFile);
      if (f != null) {
         KEY_SOUNDS.play(f, vol * mc.options.getSoundVolume(net.minecraft.sound.SoundCategory.MASTER), pitch);
      } else {
         SoundEvent sound = SoundEvent.of(Identifier.of("voidcyan", "armor_warning"));
         mc.getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.ui(sound, pitch, vol));
      }
   }
   public static boolean isPotWarningEnabled = false;
   public static boolean potWarnLowPots = true;
   public static int potWarnPotThreshold = 3;
   public static boolean potWarnLowEffects = true;
   public static int potWarnEffectThreshold = 400;
   public static boolean potWarnSound = true;
   public static boolean potWarnShowText = true;
   public static boolean potWarnUseThemeColor = true;
   public static String potWarnIgnoredEffects = "";
   public static String potWarnSoundFile = "Default Beep";
   public static int potWarningX = 10;
   public static int potWarningY = 30;
   public static float potWarningScale = 1.0F;
   public static boolean isDropPreventionEnabled = false;
   public static String dropPreventionItems = "minecraft:totem_of_undying";
   public static int dropPreventionX = 10;
   public static int dropPreventionY = 50;
   public static float dropPreventionScale = 1.0F;
   public static boolean isHitColorEnabled = false;
   public static boolean isHurtTimeEnabled = false;
   public static boolean isRobbedCheckEnabled = false;
   public static boolean robbedShowAdded = false;
   public static boolean isCustomHotbarEnabled = false;
   public static boolean customHotbarStyleSlots = true;
   public static int customHotbarOpacity = 80;
   public static int customHotbarStyle = 1;
   public static boolean customHotbarKeybinds = true;
   public static boolean customHotbarSmooth = true;
   public static boolean customHotbarTotals = true;
   public static boolean customHotbarDurabilityWarn = true;
   public static boolean customHotbarShowOffhand = false;
   public static boolean customHotbarDamageTrail = true;
   public static boolean customHotbarThemeBars = false;
   public static boolean inventoryRecipeRight = false;
   public static boolean isHotbarKeysEnabled = false;
   public static float hotbarKeysScale = 0.7F;
   public static int hotbarKeysColor = 16777215;
   public static boolean hotbarKeysShadow = true;
   public static int chatPeekKey = 90;
   public static int chatPeekMode = 0;
   public static int chatPeekOpacity = 80;
   public static boolean isChatMessageHeadsEnabled = false;
   public static boolean isContainerSearchEnabled = true;
   public static int containerSearchDarkness = 75;
   public static boolean isHealCounterEnabled = false;
   public static boolean healCounterPotions = true;
   public static boolean healCounterSoups = true;
   public static boolean healCounterHideEmpty = false;
   public static int healCounterTheme = 0;
   public static int healCounterOpacity = 60;
   public static int healCounterX = 10;
   public static int healCounterY = 200;
   public static float healCounterScale = 1.0F;
   public static boolean isItemNotifEnabled = false;
   public static boolean itemNotifIcon = true;
   public static boolean itemNotifName = true;
   public static boolean itemNotifAmount = true;
   public static boolean itemNotifEnchants = true;
   public static boolean itemNotifDurability = true;
   public static boolean itemNotifMerge = true;
   public static int itemNotifDuration = 3;
   public static int itemNotifMax = 5;
   public static int itemNotifTheme = 0;
   public static int itemNotifAnimation = 0;
   public static int itemNotifOpacity = 75;
   public static int itemNotifX = 10;
   public static int itemNotifY = 160;
   public static float itemNotifScale = 1.0F;
   public static boolean isActionDelayEnabled = false;
   public static boolean actionDelayPlace = true;
   public static boolean actionDelayBreak = true;
   public static boolean actionDelayAttack = true;
   public static boolean actionDelayUse = true;
   public static int actionDelayMode = 2;
   public static int actionDelayTheme = 0;
   public static int actionDelayAnimation = 1;
   public static int actionDelayMaxHistory = 4;
   public static int actionDelayFadeDelay = 10;
   public static int actionDelayOpacity = 50;
   public static boolean actionDelayDynamicColors = false;
   public static boolean actionDelayIcons = true;
   public static boolean actionDelayLabels = true;
   public static int actionDelayX = 10;
   public static int actionDelayY = 260;
   public static float actionDelayScale = 0.8F;
   public static boolean isGroundDistEnabled = false;
   public static boolean groundDistOnlyInAir = false;
   public static boolean groundDistLabel = true;
   public static boolean groundDistColors = true;
   public static int groundDistDecimals = 1;
   public static int groundDistTheme = 0;
   public static int groundDistOpacity = 60;
   public static int groundDistX = 10;
   public static int groundDistY = 230;
   public static float groundDistScale = 1.0F;
   public static int hurtTimeColor = 0x8A2BE2;
   public static int hurtTimeAlpha = 160;
   public static boolean hurtTimePlayers = true;
   public static boolean hurtTimeMobs = true;
   public static boolean hurtTimeSelf = false;
   /** Hurt Time also tints the armor (vanilla never tints armor). */
   public static boolean hurtTimeArmor = true;
   public static boolean isHandShaderEnabled = false;
   public static int handShaderColor = 0x3C8CFF;
   public static int handShaderAlpha = 150;
   public static boolean handShaderTextured = false;
   public static boolean handShaderGradient = true;
   public static int handShaderColor2 = 0xA6E4FF;
   public static boolean handShaderOutline = true;
   public static float handShaderLineWidth = 1.5F;
   public static boolean handShaderArm = true;
   public static boolean handShaderItems = true;
   public static boolean handShaderRainbow = false;
   /** 0 = the gradient fill; above that, a Player Shader fill style (PlayerShaderFill.STYLES). */
   public static int handShaderStyle = 0;
   public static int guiAtmosphere = 1;
   public static boolean guiAtmosphereEnabled = false;
   public static boolean guiCursorLight = true;
   public static boolean guiParallax = true;
   public static int guiCursorLightColor = -1;
   public static int guiEnvironment = 0;
   public static int guiAtmoOpacity = 100;
   public static int guiEnvOpacity = 100;
   public static int guiCardOpacity = 58;
   public static boolean isWorldEnvEnabled = false;
   public static int worldEnvType = 1;
   public static int worldEnvRate = 30;
   public static int worldEnvRadius = 14;
   /** Fog: 0 Off, 1 Auto (each type sets its own mood), 2 Custom (Fog Radius + Fog Color). */
   public static int worldEnvFogMode = 1;
   public static int worldEnvWind = 30;
   public static int worldEnvSize = 100;
   public static boolean worldEnvSounds = true;
   /** Rain and Storm: puddles fill up on open ground, mirror the sky and ripple. */
   public static boolean worldEnvPuddles = true;
   public static int worldEnvFogRadius = 48;
   public static int worldEnvFogColor = 0xC9B8D6;
   public static boolean isPlayerShaderEnabled = false;
   public static int playerShaderColor = 0xFF9A3C;
   public static boolean playerShaderSelf = false;
   public static boolean playerShaderRainbow = false;
   /** Players within this many blocks get the outline; PLAYER_SHADER_ANY (the slider's last step) = any distance. */
   public static int playerShaderRange = 257;
   public static final int PLAYER_SHADER_ANY = 257;
   public static boolean hitColorApplyToSelf = true;
   public static boolean hitColorApplyToArmor = true;
   public static boolean hitColorApplyToArmorStands = false;
   public static int hitColorRed = 255;
   public static int hitColorGreen = 0;
   public static int hitColorBlue = 0;
   public static int hitColorAlpha = 153;
   public static int hitColorDuration = 10;
   public static int customHitboxRange = 20;
   public static boolean isTotemPopColorEnabled = false;
   public static boolean totemPopColorDetectSelf = true;
   public static boolean totemPopColorDetectOthers = true;
   public static boolean totemPopColorApplyToArmor = true;
   public static boolean totemPopColorApplyToArmorStands = false;
   public static int totemPopColorRed = 255;
   public static int totemPopColorGreen = 215;
   public static int totemPopColorBlue = 0;
   public static int totemPopColorAlpha = 153;
   public static int totemPopColorDuration = 20;
   public static boolean isDamageColorEnabled = false;
   public static boolean damageColorApplyToSelf = true;
   public static boolean damageColorApplyToPlayers = false;
   public static boolean damageColorApplyToEntities = false;
   public static boolean damageColorApplyToArmor = true;
   public static boolean damageColorApplyToArmorStands = false;
   public static int damageColorRed = 255;
   public static int damageColorGreen = 0;
   public static int damageColorBlue = 0;
   public static int damageColorAlpha = 100;
   public static int damageColorDuration = 10;
   private static Vec3d lastTrackerPos = null;
   private static long lastTrackerTime = 0L;
   public static boolean isToggleSprintEnabled = false;
   public static boolean isToggleSneakEnabled = false;
   public static boolean sprintToggled = false;
   public static boolean sneakToggled = false;
   public static int toggleSprintX = 10;
   public static int toggleSprintY = 220;
   public static int toggleSneakX = 10;
   public static int toggleSneakY = 235;
   private static int[] lastDurability = new int[]{-1, -1, -1, -1};
   private static final WeakHashMap<LivingEntity, Float> entityHealthMap = new WeakHashMap<>();
   public static final List<Long> leftClickTimestamps = new ArrayList<>();
   public static final List<Long> rightClickTimestamps = new ArrayList<>();
   private static boolean wasLeftMouseDown = false;
   private static boolean wasRightMouseDown = false;
   private static final List<Long> keystrokeTimestamps = new ArrayList<>();
   public static Set<Integer> pressedKeys = new HashSet<>();
   public static boolean keystrokesShowMouse = true;
   public static String nickHiderTargetName = "";
   public static String nickHiderReplacementName = "Hidden";
   public static boolean nickHiderUseCustomColor = false;
   public static int nickHiderColor = 16733695;
   public static boolean isPeerNickEnabled = false;
   public static String peerNicknames = "";
   /** Peer Nick: 0 = the players in peerNicknames, 1 = every other player gets peerNickEveryone. */
   public static int peerNickMode = 0;
   public static String peerNickEveryone = "";
   public static List<String> friends = new ArrayList<>();
   public static boolean isFriendGreenNameTagsEnabled = false;
   public static boolean safeModeEnabled = false;
   public static boolean isNameTagItemsEnabled = false;
   public static int nameTagItemsDisplayMode = 0;
   public static boolean nameTagItemsGreyWhenUsing = true;
   public static boolean nameTagItemsShowMainHand = true;
   public static boolean nameTagItemsShowOffHand = true;
   public static boolean nameTagItemsShowTotemPop = true;
   public static boolean nameTagItemsShowArmor = true;
   public static boolean nameTagItemsShowDurability = true;
   public static boolean nameTagItemsShowSelf = false;
   public static boolean nameTagItemsOnlyFriends = false;
   public static float nameTagItemsScale = 1.0F;
   public static int invHudBorderThickness = 2;
   public static boolean invHudShowBorders = false;
   public static boolean invHudGlow = false;
   public static boolean armorStatusGlow = false;

   /** Soft outer glow around a bordered HUD box. */
   public static void drawBorderGlow(DrawContext c, int x, int y, int w, int h, int rgb) {
      for (int i = 1; i <= 6; i++) {
         int a = (int) (80.0 * Math.pow(1.0 - i / 7.0, 2.0));
         int col = a << 24 | rgb & 0xFFFFFF;
         c.fill(x - i, y - i, x + w + i, y - i + 1, col);
         c.fill(x - i, y + h + i - 1, x + w + i, y + h + i, col);
         c.fill(x - i, y - i + 1, x - i + 1, y + h + i - 1, col);
         c.fill(x + w + i - 1, y - i + 1, x + w + i, y + h + i - 1, col);
      }
   }
   public static boolean invHudShowHotbar = false;
   public static boolean invHudShowItemCount = true;
   public static int armorStatusDisplayMode = 0;
   public static boolean armorStatusShowDurabilityBar = true;
   public static int armorStatusDurabilityBarColor = -16711936;
   public static boolean armorStatusShowEmptySlots = false;
   /** Armor Status: each piece in a gray inventory-style slot, empty ones showing just the armor outline. */
   public static boolean armorStatusVanillaSlots = true;
   public static int armorStatusOrientation = 0;
   public static int armorStatusWarningThreshold = 20;
   public static boolean armorStatusWarningSound = true;
   public static String armorStatusWarningSoundFile = "Default Beep";
   public static boolean armorStatusTransparentBg = false;
   public static int editGuiKey = 93; // ] key
   public static boolean isBigHeadEnabled = false;
   public static boolean bigHeadSelf = true;
   public static boolean bigHeadFriends = true;
   public static boolean bigHeadOthers = false;
   public static float bigHeadScale = 1.5F;
   public static boolean isChinaHatEnabled = false;
   public static int chinaHatRed = 0;
   public static int chinaHatGreen = 0;
   public static int chinaHatBlue = 0;
   public static boolean chinaHatFilled = false;
   public static float chinaHatSize = 1.0F;
   public static int chinaHatStyle = 1;
   public static boolean chinaHatThemeColor = true;
   public static int chinaHatColor2 = 0xFFFFFF;
   public static int chinaHatTransparency = 0;
   public static float chinaHatHeight = 1.0F;
   public static int chinaHatSpin = 0;
   public static boolean chinaHatRim = true;
   public static boolean chinaHatFullBright = false;
   public static int chinaHatShowOn = 0;
   public static boolean is3dUiEnabled = false;
   public static int threeDUiAngle = -20;
   public static int threeDUiDepth = 160;
   public static boolean threeDUiFollowMouse = true;
   public static boolean threeDUiAnimate = true;
   /** 0 Beside You (third person, panel to the right), 1 Centered. */
   public static int threeDUiStyle = 0;
   public static boolean threeDUiThirdPerson = true;
   /** Beside You camera in front, so your player faces you; off = behind you. */
   public static boolean threeDUiFacing = true;
   public static boolean isPlayerEffectEnabled = false;
   public static int playerEffectRed = 0;
   public static int playerEffectGreen = 245;
   public static int playerEffectBlue = 255;
   public static float playerEffectSize = 2.2F;
   public static float playerEffectSpin = 1.0F;
   public static float playerEffectOpacity = 0.9F;
   public static boolean playerEffectOthers = false;
   public static int playerEffectStyle = 0;
   public static boolean playerEffectUseTheme = true;
   public static boolean playerEffectGround = true;
   public static boolean jumpEffectEnabled = true;
   public static int jumpEffectStyle = 0;
   public static boolean jumpEffectUseTheme = true;
   public static int jumpEffectRed = 0;
   public static int jumpEffectGreen = 245;
   public static int jumpEffectBlue = 255;
   public static float jumpEffectSize = 4.0F;
   public static float jumpEffectDuration = 1.0F;
   public static boolean hitParticlesEnabled = true;
   public static int hitParticleStyle = 0;
   public static int hitParticleCount = 8;
   public static float hitParticleSize = 1.0F;
   public static int hitParticleShardColor = 0xB04BD6;
   public static boolean isInvHighlightEnabled = false;
   public static String invHighlightItems = "minecraft:totem_of_undying";
   public static int invHighlightRed = 255;
   public static int invHighlightGreen = 0;
   public static int invHighlightBlue = 0;
   public static boolean isMouseStrokesEnabled = false;
   public static int mouseStrokesX = 100;
   public static int mouseStrokesY = 100;
   public static float mouseStrokesScale = 1.0F;
   public static boolean isTotemPopNotifierEnabled = false;
   public static boolean mouseStrokesShowCross = true;
   public static float mouseStrokesSensitivity = 2.0F;
   public static int mouseStrokesSymbolRed = 0;
   public static int mouseStrokesSymbolGreen = 150;
   public static int mouseStrokesSymbolBlue = 255;
   public static int mouseStrokesBoxRed = 255;
   public static boolean isTransparentShieldEnabled = false;
   public static int transparentShieldOpacity = 40;
   public static boolean isLogoutSpotsEnabled = false;
   public static boolean logoutSpotsDetectDisappears = true;
   public static boolean logoutSpotsLeaveMessages = true;
   public static boolean logoutSpotsIgnoreFriends = true;
   public static boolean logoutSpotsCreateWaypoints = false;
   public static boolean logoutSpotsSaveRotation = true;
   public static boolean logoutSpotsSaveHeldItem = true;
   public static boolean logoutSpotsSound = true;
   public static boolean logoutSpotsRemoveOnRejoin = true;
   public static boolean logoutSpotsThroughWalls = true;
   public static int logoutSpotsExpireMinutes = 60;
   private static final File CONFIG_FILE = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("voidcyan-client.properties").toFile();
   private static final File NAMED_CONFIG_DIRECTORY = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("voidcyan-client-configs").toFile();
   private static int lastKnownPing = 0;
   public static AnimatedTexture mainBackground = null;

   public static void openMainGui(MinecraftClient client, net.minecraft.client.gui.screen.Screen parent) {
      com.voidcyan.client.screen.PerGuiStyles.sync();
      client.setScreen(
         guiType == 2 ? new com.voidcyan.client.screen.OrbitGuiScreen()
            : guiType == 4 ? new com.voidcyan.client.screen.CardsGuiScreen()
            : guiType == 5 ? new com.voidcyan.client.screen.StandardGuiScreen()
            : new ClickGuiScreen(parent)
      );
   }

   public static int getModuleKey(String moduleName) {
      return moduleKeybinds.getOrDefault(moduleName, -1);
   }

   public static void setModuleKey(String moduleName, int key) {
      moduleKeybinds.put(moduleName, key);
   }

   /** Modules that cannot be toggled on while Safe Mode is active. */
   private static final Set<String> SAFE_MODE_BLOCKED_MODULES = Set.of("Health Indicators", "Name Tag Items", "Target HUD");

   /** True when Safe Mode prevents toggling the given module on. */
   public static boolean isSafeModeBlocked(String moduleName) {
      return safeModeEnabled && moduleName != null && SAFE_MODE_BLOCKED_MODULES.contains(moduleName);
   }

   public static void showSafeModeBlockedNotification(String moduleName) {
      showNotification("Safe Mode: " + moduleName + " is locked");
   }

   public static void toggleModule(String name) {
      if (FeatureModules.toggle(name)) return;
      if (com.voidcyan.client.more.MoreModules.toggle(name)) return;
      switch (name) {
         case "Inv Highlight":
            isInvHighlightEnabled = !isInvHighlightEnabled;
            break;
         case "Target HUD":
            if (isSafeModeBlocked(name)) {
               showSafeModeBlockedNotification(name);
               break;
            }

            isTargetHudEnabled = !isTargetHudEnabled;
            break;
         case "Combo Counter":
            isComboCounterEnabled = !isComboCounterEnabled;
            break;
         case "Ping Display":
            isPingDisplayEnabled = !isPingDisplayEnabled;
            break;
         case "Server Info":
            isServerInfoEnabled = !isServerInfoEnabled;
            break;
         case "FreeLook":
            isFreelookEnabled = !isFreelookEnabled;
            break;
         case "Zoom":
            isZoomEnabled = !isZoomEnabled;
            break;
         case "Fullbright":
            isFullbrightEnabled = !isFullbrightEnabled;
            break;
         case "Big Items":
            isBigItemsEnabled = !isBigItemsEnabled;
            break;
         case "Item Physics":
            isItemPhysicsEnabled = !isItemPhysicsEnabled;
            break;
         case "Low Health Alarm":
            isLowHealthAlarmEnabled = !isLowHealthAlarmEnabled;
            break;
         case "Pot Warning":
            isPotWarningEnabled = !isPotWarningEnabled;
            break;
         case "Hit Color":
            isHitColorEnabled = !isHitColorEnabled;
            break;
         case "Hurt Time":
            isHurtTimeEnabled = !isHurtTimeEnabled;
            break;
         case "Did I Get Robbed":
            isRobbedCheckEnabled = !isRobbedCheckEnabled;
            break;
         case "Custom Hotbar":
            isCustomHotbarEnabled = !isCustomHotbarEnabled;
            break;
         case "Hotbar Keys":
            isHotbarKeysEnabled = !isHotbarKeysEnabled;
            break;
         case "Heal Counter":
            isHealCounterEnabled = !isHealCounterEnabled;
            break;
         case "Supplies HUD":
            com.voidcyan.client.module.SuppliesHud.enabled = !com.voidcyan.client.module.SuppliesHud.enabled;
            break;
         case "Elytra HUD":
            com.voidcyan.client.module.ElytraHud.enabled = !com.voidcyan.client.module.ElytraHud.enabled;
            break;
         case "Shield Timer":
            com.voidcyan.client.module.ShieldTimer.enabled = !com.voidcyan.client.module.ShieldTimer.enabled;
            break;
         case "Kill Feed":
            com.voidcyan.client.module.KillFeed.enabled = !com.voidcyan.client.module.KillFeed.enabled;
            break;
         case "Kill Streak":
            com.voidcyan.client.module.KillStreak.enabled = !com.voidcyan.client.module.KillStreak.enabled;
            break;
         case "Light Level Overlay":
            com.voidcyan.client.module.LightLevelOverlay.enabled = !com.voidcyan.client.module.LightLevelOverlay.enabled;
            break;
         case "Session Recap":
            com.voidcyan.client.module.SessionRecap.enabled = !com.voidcyan.client.module.SessionRecap.enabled;
            break;
         case "Item Notifications":
            isItemNotifEnabled = !isItemNotifEnabled;
            break;
         case "Action Delay":
            isActionDelayEnabled = !isActionDelayEnabled;
            break;
         case "Ground Distance":
            isGroundDistEnabled = !isGroundDistEnabled;
            break;
         case "Hand Shader":
            isHandShaderEnabled = !isHandShaderEnabled;
            break;
         case "World Environment":
            isWorldEnvEnabled = !isWorldEnvEnabled;
            break;
         case "Flower Field":
            com.voidcyan.client.module.FlowerField.toggle();
            break;
         case "Custom Sky":
            com.voidcyan.client.module.CustomSky.enabled = !com.voidcyan.client.module.CustomSky.enabled;
            break;
         case "Meteor Shower":
            com.voidcyan.client.module.CustomSky.meteors = !com.voidcyan.client.module.CustomSky.meteors;
            break;
         case "Chess":
            // Its keybind opens the board
            MinecraftClient.getInstance().setScreen(new com.voidcyan.client.screen.ChessScreen(MinecraftClient.getInstance().currentScreen));
            break;
         case "Drugs":
            com.voidcyan.client.module.Drugs.enabled = !com.voidcyan.client.module.Drugs.enabled;
            break;
         case "Kill Effects":
            com.voidcyan.client.module.KillEffects.enabled = !com.voidcyan.client.module.KillEffects.enabled;
            break;
         case "Dynamic Island":
            com.voidcyan.client.module.IslandHud.enabled = !com.voidcyan.client.module.IslandHud.enabled;
            break;
         case "Player Shader":
            isPlayerShaderEnabled = !isPlayerShaderEnabled;
            break;
         case "Drop Prevention":
            isDropPreventionEnabled = !isDropPreventionEnabled;
            break;
         case "Custom Hitbox":
            isCustomHitboxEnabled = !isCustomHitboxEnabled;
            break;
         case "Hit Marker":
         case "Damage Hearts":
            isDamageHeartsEnabled = !isDamageHeartsEnabled;
            break;
         case "Health Indicators":
            if (isSafeModeBlocked(name)) {
               showSafeModeBlockedNotification(name);
               break;
            }

            isHealthIndicatorsEnabled = !isHealthIndicatorsEnabled;
            break;
         case "Custom Crosshair":
            isCustomCrosshairEnabled = !isCustomCrosshairEnabled;
            break;
         case "Waypoints":
            isWaypointsEnabled = !isWaypointsEnabled;
            break;
         case "Attack Indicator", "Attack Aura":
            attackIndicatorEnabled = !attackIndicatorEnabled;
            break;
         case "Custom F3":
            isCustomF3Enabled = !isCustomF3Enabled;
            break;
         case "Totem Trace":
            isTotemTraceEnabled = !isTotemTraceEnabled;
            break;
         case "Name Tag Items":
            if (isSafeModeBlocked(name)) {
               showSafeModeBlockedNotification(name);
               break;
            }

            isNameTagItemsEnabled = !isNameTagItemsEnabled;
            break;
         case "Nick Hider":
            isNickHiderEnabled = !isNickHiderEnabled;
            break;
         case "Peer Nick":
            isPeerNickEnabled = !isPeerNickEnabled;
            break;
         case "Notifications":
            isNotificationsEnabled = !isNotificationsEnabled;
            break;
         case "Saturation":
            isAppleSkinEnabled = !isAppleSkinEnabled;
            break;
         case "Player Trail":
            isPlayerTrailEnabled = !isPlayerTrailEnabled;
            break;
         case "Stopwatch":
            isStopwatchEnabled = !isStopwatchEnabled;
            break;
         case "TPS Display":
            isTpsDisplayEnabled = !isTpsDisplayEnabled;
            break;
         case "Watermark":
            isWatermarkEnabled = !isWatermarkEnabled;
            break;
         case "Keybinds Display":
            isKeybindsDisplayEnabled = !isKeybindsDisplayEnabled;
            break;
         case "ArrayList":
            isArrayListEnabled = !isArrayListEnabled;
            break;
         case "FPS Graph":
            isFpsGraphEnabled = !isFpsGraphEnabled;
            break;
         case "Speed Display":
            isSpeedDisplayEnabled = !isSpeedDisplayEnabled;
            break;
         case "Biome Display":
            isBiomeDisplayEnabled = !isBiomeDisplayEnabled;
            break;
         case "Donut Regions":
            isDonutRegionsEnabled = !isDonutRegionsEnabled;
            break;
         case "Minimap":
            com.voidcyan.client.module.Minimap.enabled = !com.voidcyan.client.module.Minimap.enabled;
            break;
         case "Now Playing":
            com.voidcyan.client.module.NowPlaying.enabled = !com.voidcyan.client.module.NowPlaying.enabled;
            break;
         case "Entity Counter":
            isEntityCounterEnabled = !isEntityCounterEnabled;
            break;
         case "IRL Clock":
            isIrlClockEnabled = !isIrlClockEnabled;
            break;
         case "Totem Counter":
            isTotemCounterEnabled = !isTotemCounterEnabled;
            break;
         case "Arrow Counter":
            isArrowCounterEnabled = !isArrowCounterEnabled;
            break;
         case "Reach Display":
            isReachDisplayEnabled = !isReachDisplayEnabled;
            break;
         case "Pack Display":
            isPackDisplayEnabled = !isPackDisplayEnabled;
            break;
         case "Block Indicator":
            isBlockIndicatorEnabled = !isBlockIndicatorEnabled;
            break;
         case "Death Info":
            isDeathInfoEnabled = !isDeathInfoEnabled;
            break;
         case "Toggle Sprint":
            isToggleSprintEnabled = !isToggleSprintEnabled;
            break;
         case "Toggle Sneak":
            isToggleSneakEnabled = !isToggleSneakEnabled;
            break;
         case "Time Changer":
            isTimeChangerEnabled = !isTimeChangerEnabled;
            break;
         case "TNT Timer":
            isTntTimerEnabled = !isTntTimerEnabled;
            break;
         case "Custom Text":
            isTextHudEnabled = !isTextHudEnabled;
            break;
         case "Big Head":
            isBigHeadEnabled = !isBigHeadEnabled;
            break;
         case "China Hat":
            isChinaHatEnabled = !isChinaHatEnabled;
            break;
         case "3D UI":
            is3dUiEnabled = !is3dUiEnabled;
            break;
         case "Player Effect":
            isPlayerEffectEnabled = !isPlayerEffectEnabled;
            break;
         case "HUD Animations":
            com.voidcyan.client.module.HudAnim.enabled = !com.voidcyan.client.module.HudAnim.enabled;
            break;
         case "Force Aura":
            com.voidcyan.client.cosmetic.Cosmetics.forceEnabled = !com.voidcyan.client.cosmetic.Cosmetics.forceEnabled;
            break;
         case "Emotes":
            com.voidcyan.client.cosmetic.Emotes.enabled = !com.voidcyan.client.cosmetic.Emotes.enabled;
            break;
         case "Mouse Strokes":
            isMouseStrokesEnabled = !isMouseStrokesEnabled;
            break;
         case "Totem Pop Notifier":
            isTotemPopNotifierEnabled = !isTotemPopNotifierEnabled;
            break;
         case "Logout Spots":
            isLogoutSpotsEnabled = !isLogoutSpotsEnabled;
            break;
         case "Transparent Shield":
            isTransparentShieldEnabled = !isTransparentShieldEnabled;
            break;
         case "FPS Counter":
            isFpsCounterEnabled = !isFpsCounterEnabled;
            break;
         case "Coordinates":
            isCoordinatesEnabled = !isCoordinatesEnabled;
            break;
         case "Keyboard Sounds":
            isKeyboardSoundsEnabled = !isKeyboardSoundsEnabled;
            break;
         case "Play Keyboard Sound":
            if (isKeyboardSoundsEnabled && !keyboardSoundsEveryKey) playKeyboardSound();
            break;
         case "Copy Coordinates":
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
               client.keyboard.setClipboard((int)client.player.getX() + ", " + (int)client.player.getY() + ", " + (int)client.player.getZ());
            }

            break;
         case "CPS Counter":
            isCpsEnabled = !isCpsEnabled;
            break;
         case "Keystrokes":
            isKeystrokesEnabled = !isKeystrokesEnabled;
            break;
         case "Compass":
            isCompassEnabled = !isCompassEnabled;
            break;
         case "Stats HUD":
            isStatsHudEnabled = !isStatsHudEnabled;
            break;
         case "Effects":
            CritEffectsManager.enabled = !CritEffectsManager.enabled;
            saveConfig();
            break;
         case "Armor Status":
            isArmorStatusEnabled = !isArmorStatusEnabled;
            break;
         case "Potion Status":
            isPotionStatusEnabled = !isPotionStatusEnabled;
            break;
         case "Inventory":
            isInvHudEnabled = !isInvHudEnabled;
      }
   }

   public static void applyTheme(String theme) {
      if (theme == null) return;
      colorTheme = theme;
      String lower = theme.toLowerCase().trim();
      if (lower.startsWith("cyan")) {
         rgbChromaEnabled = false;
         primaryColorR = 0; primaryColorG = 255; primaryColorB = 255;
      } else if (lower.equals("red")) {
         rgbChromaEnabled = false;
         primaryColorR = 255; primaryColorG = 30; primaryColorB = 30;
      } else if (lower.contains("oled")) {
         rgbChromaEnabled = false;
         primaryColorR = 5; primaryColorG = 5; primaryColorB = 5;
      } else if (lower.equals("rainbow")) {
         rgbChromaEnabled = true;
      } else if (lower.equals("white")) {
         rgbChromaEnabled = false;
         primaryColorR = 255; primaryColorG = 255; primaryColorB = 255;
      } else if (lower.equals("pink")) {
         rgbChromaEnabled = false;
         primaryColorR = 255; primaryColorG = 105; primaryColorB = 180;
      } else if (lower.equals("orange") || lower.equals("orenge")) {
         rgbChromaEnabled = false;
         primaryColorR = 255; primaryColorG = 140; primaryColorB = 0;
      } else if (lower.equals("blue")) {
         rgbChromaEnabled = false;
         primaryColorR = 30; primaryColorG = 144; primaryColorB = 255;
      } else if (lower.equals("black")) {
         rgbChromaEnabled = false;
         primaryColorR = 25; primaryColorG = 25; primaryColorB = 25;
      } else if (lower.contains("magnte") || lower.contains("magenta")) {
         rgbChromaEnabled = false;
         primaryColorR = 255; primaryColorG = 0; primaryColorB = 255;
      } else if (lower.equals("purple")) {
         rgbChromaEnabled = false;
         primaryColorR = 147; primaryColorG = 51; primaryColorB = 234;
      } else if (lower.equals("lime")) {
         rgbChromaEnabled = false;
         primaryColorR = 50; primaryColorG = 205; primaryColorB = 50;
      } else if (lower.equals("emerald")) {
         rgbChromaEnabled = false;
         primaryColorR = 0; primaryColorG = 201; primaryColorB = 87;
      } else if (lower.equals("sunset")) {
         rgbChromaEnabled = false;
         primaryColorR = 255; primaryColorG = 94; primaryColorB = 77;
      } else if (lower.equals("gold")) {
         rgbChromaEnabled = false;
         primaryColorR = 255; primaryColorG = 215; primaryColorB = 0;
      } else if (lower.equals("rose")) {
         rgbChromaEnabled = false;
         primaryColorR = 255; primaryColorG = 51; primaryColorB = 102;
      } else if (lower.equals("lavender")) {
         rgbChromaEnabled = false;
         primaryColorR = 180; primaryColorG = 130; primaryColorB = 240;
      } else if (lower.equals("coral")) {
         rgbChromaEnabled = false;
         primaryColorR = 255; primaryColorG = 127; primaryColorB = 80;
      } else if (lower.equals("ice blue")) {
         rgbChromaEnabled = false;
         primaryColorR = 135; primaryColorG = 206; primaryColorB = 250;
      } else if (lower.equals("mint")) {
         rgbChromaEnabled = false;
         primaryColorR = 64; primaryColorG = 224; primaryColorB = 208;
      } else if (lower.equals("midnight")) {
         rgbChromaEnabled = false;
         primaryColorR = 25; primaryColorG = 25; primaryColorB = 112;
      }
      secondaryColorR = Math.max(0, primaryColorR * 2 / 3);
      secondaryColorG = Math.max(0, primaryColorG * 2 / 3);
      secondaryColorB = Math.max(0, primaryColorB * 2 / 3);
      saveConfig();
   }

   private static long rainbowPrimaryAt = -1L;
   private static int rainbowPrimarySpeed;
   private static int rainbowPrimary;

   // Called dozens of times per frame; the rainbow value only depends on the current millisecond and speed, so memoize it.
   public static int getPrimaryColor() {
      if (rgbChromaEnabled || "Rainbow".equalsIgnoreCase(colorTheme)) {
         long now = System.currentTimeMillis();
         if (now != rainbowPrimaryAt || rgbSpeed != rainbowPrimarySpeed) {
            float speed = Math.max(1, rgbSpeed) * 0.15F;
            float hue = (float)((now * speed) % 3600.0) / 3600.0F;
            rainbowPrimary = 0xFF000000 | (java.awt.Color.HSBtoRGB(hue, 0.85F, 1.0F) & 0x00FFFFFF);
            rainbowPrimaryAt = now;
            rainbowPrimarySpeed = rgbSpeed;
         }
         return rainbowPrimary;
      }
      return 0xFF000000 | primaryColorR << 16 | primaryColorG << 8 | primaryColorB;
   }

   public static int getSecondaryColor() {
      if (rgbChromaEnabled || "Rainbow".equalsIgnoreCase(colorTheme)) {
         float speed = Math.max(1, rgbSpeed) * 0.15F;
         float hue = (float)(((System.currentTimeMillis() * speed) + 900.0) % 3600.0) / 3600.0F;
         int rgb = java.awt.Color.HSBtoRGB(hue, 0.85F, 0.8F);
         return 0xFF000000 | (rgb & 0x00FFFFFF);
      }
      return 0xFF000000 | secondaryColorR << 16 | secondaryColorG << 8 | secondaryColorB;
   }

   public static boolean shouldUpdateHudValues() {
      if (hudFpsLimit <= 0) {
         return true;
      } else {
         long now = System.currentTimeMillis();
         long interval = 1000L / hudFpsLimit;
         if (now - lastHudUpdateTime >= interval) {
            lastHudUpdateTime = now;
            return true;
         } else {
            return false;
         }
      }
   }

   /** Writes every color overlay row (cheap: rows whose color didn't change aren't uploaded again). */
   public static void updateHitColorTexture() {
      writeOverlayRow(OVERLAY_VANILLA_ROW, VANILLA_HURT_ARGB);
      writeOverlayRow(OVERLAY_HURT_TIME_ROW, clampedArgb(255 - hurtTimeAlpha, hurtTimeColor >> 16 & 255, hurtTimeColor >> 8 & 255, hurtTimeColor & 255));
      writeOverlayRow(OVERLAY_HIT_ROW, clampedArgb(hitColorAlpha, hitColorRed, hitColorGreen, hitColorBlue));
      writeOverlayRow(OVERLAY_DAMAGE_ROW, clampedArgb(damageColorAlpha, damageColorRed, damageColorGreen, damageColorBlue));
      writeOverlayRow(OVERLAY_TOTEM_ROW, clampedArgb(totemPopColorAlpha, totemPopColorRed, totemPopColorGreen, totemPopColorBlue));
   }

   private static int clampedArgb(int a, int r, int g, int b) {
      return MathHelper.clamp(a, 0, 255) << 24 | MathHelper.clamp(r, 0, 255) << 16 | MathHelper.clamp(g, 0, 255) << 8 | MathHelper.clamp(b, 0, 255);
   }

   /*
    * Entity color overlays. The overlay texture has 16 rows; rows 0-7 are all vanilla's hurt red and only row 3 is ever
    * used, so each effect gets a row of its own and an entity just picks the row it needs. (Rewriting one shared row per
    * entity doesn't work: everything is drawn later in one batch, so the last color written would show on everyone.)
    * The shader keeps "alpha" of the entity's own color: alpha 255 = no tint, 0 = solid color.
    */
   public static final int OVERLAY_VANILLA_ROW = 3;
   public static final int OVERLAY_HURT_TIME_ROW = 4;
   public static final int OVERLAY_HIT_ROW = 5;
   public static final int OVERLAY_DAMAGE_ROW = 6;
   public static final int OVERLAY_TOTEM_ROW = 7;
   /** Vanilla's hurt red (keeps 70% of the entity's color). */
   private static final int VANILLA_HURT_ARGB = 0xB2FF0000;
   private static NativeImageBackedTexture lastOverlayTexture;
   private static final int[] lastOverlayArgb = new int[8];
   private static final boolean[] overlayWritten = new boolean[8];

   private static void writeOverlayRow(int row, int argbColor) {
      if (overlayTextureInstance != null) {
         try {
            NativeImageBackedTexture texture = ((OverlayTextureAccessor)overlayTextureInstance).voidcyan$getTexture();
            if (texture == null) {
               return;
            }

            if (texture != lastOverlayTexture) {
               lastOverlayTexture = texture;
               java.util.Arrays.fill(overlayWritten, false);
            }

            NativeImage image = texture.getImage();
            if (image == null || overlayWritten[row] && argbColor == lastOverlayArgb[row]) {
               return;
            }

            for (int u = 0; u < 16; u++) {
               image.setColorArgb(u, row, argbColor);
            }

            texture.upload();
            lastOverlayArgb[row] = argbColor;
            overlayWritten[row] = true;
         } catch (Exception ignored) {
         }
      }
   }

   /**
    * Overlay row for an entity's body or armor this frame, or -1 to leave vanilla's (red while hurt, nothing on armor).
    * Order: totem pop, damage, hit flash, then while hurt: Hurt Time, then Hit Color.
    */
   public static int overlayRowFor(int entityId, boolean hurt, boolean armor, boolean armorStand) {
      if (shouldApplyTotemPopColor(entityId) && (!armor || totemPopColorApplyToArmor && (!armorStand || totemPopColorApplyToArmorStands))) return OVERLAY_TOTEM_ROW;
      if (shouldApplyDamageColor(entityId) && (!armor || damageColorApplyToArmor && (!armorStand || damageColorApplyToArmorStands))) return OVERLAY_DAMAGE_ROW;
      boolean hitArmorOk = !armor || hitColorApplyToArmor && (!armorStand || hitColorApplyToArmorStands);
      if (shouldApplyHitColor(entityId) && hitArmorOk) return OVERLAY_HIT_ROW;
      if (!hurt) return -1;
      if (hurtTimeApplies(entityId) && (!armor || hurtTimeArmor)) return OVERLAY_HURT_TIME_ROW;
      if (isHitColorEnabled && hitArmorOk) {
         MinecraftClient client = MinecraftClient.getInstance();
         boolean self = client.player != null && entityId == client.player.getId();
         if (!self || hitColorApplyToSelf) return OVERLAY_HIT_ROW;
      }

      return -1;
   }

   public static void flashHitColor(Entity entity) {
      if (isHitColorEnabled && entity != null) {
         hitColorEntityId = entity.getId();
         hitColorUntil = System.currentTimeMillis() + hitColorDuration * 25;
      }
   }

   public static boolean shouldApplyHitColor(int entityId) {
      return isHitColorEnabled && entityId == hitColorEntityId && System.currentTimeMillis() < hitColorUntil;
   }

   public static void flashTotemPopColor(Entity entity) {
      if (isTotemPopColorEnabled && entity != null) {
         totemPopColorEntityId = entity.getId();
         totemPopColorUntil = System.currentTimeMillis() + totemPopColorDuration * 50;
      }
   }

   public static boolean shouldApplyTotemPopColor(int entityId) {
      return isTotemPopColorEnabled && entityId == totemPopColorEntityId && System.currentTimeMillis() < totemPopColorUntil;
   }

   public static void flashDamageColor(Entity entity) {
      if (isDamageColorEnabled && entity != null) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            boolean isSelf = entity.getId() == client.player.getId();
            boolean isPlayer = entity instanceof PlayerEntity;
            if ((!isSelf || damageColorApplyToSelf) && (isSelf || !isPlayer || damageColorApplyToPlayers) && (isSelf || isPlayer || damageColorApplyToEntities)) {
               damageColorEntityId = entity.getId();
               damageColorUntil = System.currentTimeMillis() + damageColorDuration * 50;
            }
         }
      }
   }

   public static boolean shouldApplyDamageColor(int entityId) {
      return isDamageColorEnabled && entityId == damageColorEntityId && System.currentTimeMillis() < damageColorUntil;
   }

   /** Hurt Time is on and this entity passes its Players / Mobs / Self filter. */
   private static boolean hurtTimeApplies(int entityId) {
      if (!isHurtTimeEnabled) return false;
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world == null || client.player == null) return false;
      Entity e = client.world.getEntityById(entityId);
      if (e == null) return false;
      return e == client.player ? hurtTimeSelf : e instanceof PlayerEntity ? hurtTimePlayers : hurtTimeMobs;
   }

   public static void onHitColorChanged() {
      updateHitColorTexture();
   }

   public static void showNotification(String message) {
      activeNotifications.add(new Notification(message, 2000L));
   }

   public static int getTotemTraceColor() {
      return clampedArgb(totemTraceColorAlpha, totemTraceColorRed, totemTraceColorGreen, totemTraceColorBlue);
   }

   private static String bigItemsParsedSource;
   private static String[] bigItemsParsed = new String[0];

   public static boolean isBigItem(ItemStack stack) {
      if (isBigItemsEnabled && stack != null && !stack.isEmpty() && bigItemsItemIds != null) {
         // Re-split only when the setting string changes (this runs per item entity per frame).
         if (bigItemsItemIds != bigItemsParsedSource) {
            bigItemsParsed = Arrays.stream(bigItemsItemIds.split("[\\s,;]+")).map(String::trim).filter(s -> !s.isEmpty()).toArray(String[]::new);
            bigItemsParsedSource = bigItemsItemIds;
         }

         Identifier itemId = Registries.ITEM.getId(stack.getItem());
         String actualPath = itemId.getPath();
         String actualId = itemId.toString();
         // accept both "minecraft:golden_apple" and bare "golden_apple"
         for (String req : bigItemsParsed) {
            if (actualId.equalsIgnoreCase(req) || actualPath.equalsIgnoreCase(req)) {
               return true;
            }
         }
      }
      return false;
   }

   public static List<String> getNamedConfigNames() {
      if (!NAMED_CONFIG_DIRECTORY.exists()) {
         return List.of();
      } else {
         File[] files = NAMED_CONFIG_DIRECTORY.listFiles((dir, name) -> name.endsWith(".properties"));
         if (files == null) {
            return List.of();
         } else {
            List<String> names = new ArrayList<>();

            for (File file : files) {
               String filename = file.getName();
               names.add(filename.substring(0, filename.length() - ".properties".length()));
            }

            names.sort(String.CASE_INSENSITIVE_ORDER);
            return names;
         }
      }
   }

   public static boolean saveNamedConfig(String requestedName) {
      String name = sanitizeConfigName(requestedName);
      if (name.isEmpty()) {
         return false;
      } else {
         saveConfig();

         try {
            NAMED_CONFIG_DIRECTORY.mkdirs();
            Files.copy(CONFIG_FILE.toPath(), new File(NAMED_CONFIG_DIRECTORY, name + ".properties").toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
         } catch (IOException var3) {
            return false;
         }
      }
   }

   public static boolean loadNamedConfig(String requestedName) {
      String name = sanitizeConfigName(requestedName);
      File source = new File(NAMED_CONFIG_DIRECTORY, name + ".properties");
      if (!name.isEmpty() && source.isFile()) {
         try {
            Files.copy(source.toPath(), CONFIG_FILE.toPath(), StandardCopyOption.REPLACE_EXISTING);
            loadConfig();
            syncDamageHeartsToModule();
            return true;
         } catch (IOException var4) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean deleteNamedConfig(String requestedName) {
      String name = sanitizeConfigName(requestedName);
      if (name.isEmpty()) {
         return false;
      } else {
         File file = new File(NAMED_CONFIG_DIRECTORY, name + ".properties");
         return file.isFile() && file.delete();
      }
   }

   private static String sanitizeConfigName(String name) {
      return name == null ? "" : name.trim().replaceAll("[^a-zA-Z0-9 _-]", "").replace(' ', '_');
   }

   public static void updateNameProtectMappings(MinecraftClient client) {
      if (client.player != null && client.world != null) {
         String sessionUsername = client.getSession().getUsername();
         String localPlayerName = client.player != null && client.player.getGameProfile() != null ? client.player.getGameProfile().name() : "";
         String targetName = nickHiderTargetName.isEmpty() ? sessionUsername : nickHiderTargetName;
         String replacementName = nickHiderReplacementName.isEmpty() ? "Hidden" : nickHiderReplacementName;
         Map<String, String> extraReplacements = new HashMap<>();
         if (sessionUsername != null && !sessionUsername.isEmpty()) {
            extraReplacements.put(sessionUsername, replacementName);
         }

         if (localPlayerName != null && !localPlayerName.isEmpty()) {
            extraReplacements.put(localPlayerName, replacementName);
         }

         if (client.player != null) {
            String entityName = client.player.getName().getString();
            if (entityName != null && !entityName.isEmpty()) {
               extraReplacements.put(entityName, replacementName);
            }

            String displayName = client.player.getDisplayName().getString();
            if (displayName != null && !displayName.isEmpty()) {
               extraReplacements.put(displayName, replacementName);
            }
         }

         NameProtect.INSTANCE.updateMappings(targetName, replacementName, extraReplacements);
      }
   }

   /** First launch: seed the config file with the bundled default layout, so every new install starts the same. */
   private static void installDefaultConfig() {
      if (CONFIG_FILE.exists()) return;
      try (java.io.InputStream in = VoidCyanClient.class.getResourceAsStream("/assets/voidcyan/default_config.properties")) {
         if (in == null) return;
         CONFIG_FILE.getParentFile().mkdirs();
         Files.copy(in, CONFIG_FILE.toPath(), StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception e) {
         System.err.println("[VoidCyan] Could not install default config: " + e);
      }
   }

   private static void loadConfig() {
      Properties props = new Properties();
      installDefaultConfig();
      if (CONFIG_FILE.exists()) {
         try (FileReader reader = new FileReader(CONFIG_FILE)) {
            props.load(reader);
            isInvHudEnabled = Boolean.parseBoolean(props.getProperty("invHudEnabled", "true"));
            editGuiBgEnabled = Boolean.parseBoolean(props.getProperty("editGuiBgEnabled", "false"));
            clickGuiBgEnabled = Boolean.parseBoolean(props.getProperty("clickGuiBgEnabled", "true"));
            guiBgOpacity = pInt(props, "guiBgOpacity", "128");
            guiBackgroundImagePath = props.getProperty("guiBackgroundImagePath", "");
            OptimizeManager.optimizeItems = Boolean.parseBoolean(props.getProperty("optimizeItems", "true"));
            OptimizeManager.optimizeChests = Boolean.parseBoolean(props.getProperty("optimizeChests", "true"));
            OptimizeManager.optimizeSigns = Boolean.parseBoolean(props.getProperty("optimizeSigns", "true"));
            OptimizeManager.optimizePlayers = Boolean.parseBoolean(props.getProperty("optimizePlayers", "false"));
            OptimizeManager.glassBlocksView = Boolean.parseBoolean(props.getProperty("optimizeGlassBlocksView", "false"));
            OptimizeManager.cullHiddenMobs = Boolean.parseBoolean(props.getProperty("optimizeCullHiddenMobs", "false"));
            OptimizeManager.entityDistance = Math.max(0, Math.min(256, pInt(props, "optimizeEntityDistance", "0")));
            OptimizeManager.blockEntityDistance = Math.max(0, Math.min(64, pInt(props, "optimizeBlockEntityDistance", "0")));
            OptimizeManager.hideBlockParticles = Boolean.parseBoolean(props.getProperty("optimizeHideBlockParticles", "false"));
            OptimizeManager.hideExplosionParticles = Boolean.parseBoolean(props.getProperty("optimizeHideExplosionParticles", "false"));
            OptimizeManager.hideWeather = Boolean.parseBoolean(props.getProperty("optimizeHideWeather", "false"));
            OptimizeManager.unfocusedFps = Math.max(0, Math.min(60, pInt(props, "optimizeUnfocusedFps", "0")));
            OptimizeManager.afkFps = Math.max(0, Math.min(60, pInt(props, "optimizeAfkFps", "0")));
            OptimizeManager.particleCapPerTick = Math.max(0, Math.min(500, pInt(props, "optimizeParticleCap", "0")));
            OptimizeManager.particleDistance = Math.max(0, Math.min(64, pInt(props, "optimizeParticleDistance", "0")));
            OptimizeManager.nameTagDistance = Math.max(0, Math.min(64, pInt(props, "optimizeNameTagDistance", "0")));
            OptimizeManager.hideClouds = Boolean.parseBoolean(props.getProperty("optimizeHideClouds", "false"));
            OptimizeManager.freezeTextureAnimations = Boolean.parseBoolean(props.getProperty("optimizeFreezeTextures", "false"));
            OptimizeManager.cleanOnLeave = Boolean.parseBoolean(props.getProperty("optimizeCleanOnLeave", "false"));
            OptimizeManager.renderDistanceCap = Math.max(0, Math.min(32, pInt(props, "optimizeRenderDistanceCap", "0")));
            if (OptimizeManager.renderDistanceCap == 1) OptimizeManager.renderDistanceCap = 2;
            OptimizeManager.cullHiddenEntities = Boolean.parseBoolean(props.getProperty("optimizeCullHiddenEntities", "false"));
            OptimizeManager.cullHiddenBlockEntities = Boolean.parseBoolean(props.getProperty("optimizeCullHiddenBlockEntities", "false"));
            OptimizeManager.adaptiveTargetFps = Math.max(0, Math.min(240, pInt(props, "optimizeAdaptiveTargetFps", "0")));
            com.voidcyan.client.OptimizeVideo.backup = props.getProperty("optimizeVideoBackup", "");
            OptimizeManager.hudFpsLimit = Math.max(0, Math.min(360, pInt(props, "hudRenderFpsLimit", "0")));
            OptimizeManager.signTextDistance = Math.max(1, Math.min(128, pInt(props, "optimizeSignTextDistance", "48")));
            OptimizeManager.optimizeSoundSpam = Boolean.parseBoolean(props.getProperty("optimizeSoundSpam", "false"));
            OptimizeManager.optimizePistons = Boolean.parseBoolean(props.getProperty("optimizePistons", "false"));
            OptimizeManager.optimizeChestLids = Boolean.parseBoolean(props.getProperty("optimizeChestLids", "false"));
            OptimizeManager.optimizeTnt = Boolean.parseBoolean(props.getProperty("optimizeTnt", "false"));
            OptimizeManager.optimizeXpOrbs = Boolean.parseBoolean(props.getProperty("optimizeXpOrbs", "false"));
            OptimizeManager.optimizeFallingBlocks = Boolean.parseBoolean(props.getProperty("optimizeFallingBlocks", "false"));
            OptimizeManager.optimizeFireworks = Boolean.parseBoolean(props.getProperty("optimizeFireworks", "false"));
            OptimizeManager.optimizeItemFrames = Boolean.parseBoolean(props.getProperty("optimizeItemFrames", "false"));
            OptimizeManager.optimizeShadows = Boolean.parseBoolean(props.getProperty("optimizeShadows", "false"));
            OptimizeManager.optimizePersistentChunks = Boolean.parseBoolean(props.getProperty("optimizePersistentChunks", "false"));
            CritEffectsManager.enabled = Boolean.parseBoolean(props.getProperty("critEffects", "false"));
            isFpsCounterEnabled = Boolean.parseBoolean(props.getProperty("fpsCounterEnabled", "false"));
            isCoordinatesEnabled = Boolean.parseBoolean(props.getProperty("coordinatesEnabled", "false"));
            isCpsEnabled = Boolean.parseBoolean(props.getProperty("cpsEnabled", "false"));
            isKeystrokesEnabled = Boolean.parseBoolean(props.getProperty("keystrokesEnabled", "false"));
            isNickHiderEnabled = Boolean.parseBoolean(props.getProperty("nickHiderEnabled", "false"));
            isPeerNickEnabled = Boolean.parseBoolean(props.getProperty("peerNickEnabled", "false"));
            peerNicknames = props.getProperty("peerNicknames", "");
            peerNickMode = pInt(props, "peerNickMode", "0") == 1 ? 1 : 0;
            peerNickEveryone = props.getProperty("peerNickEveryone", "");
            // Before the Everyone mode, a nick typed without "name=" was meant for everyone
            if (!props.containsKey("peerNickMode") && !peerNicknames.isBlank() && !peerNicknames.contains("=")) {
               peerNickEveryone = peerNicknames.trim();
               peerNicknames = "";
               peerNickMode = 1;
            }
            isFriendGreenNameTagsEnabled = Boolean.parseBoolean(props.getProperty("friendGreenNameTagsEnabled", "false"));
            safeModeEnabled = Boolean.parseBoolean(props.getProperty("safeModeEnabled", "false"));
            isNameTagItemsEnabled = Boolean.parseBoolean(props.getProperty("nameTagItemsEnabled", "false"));
            nameTagItemsDisplayMode = pInt(props, "nameTagItemsDisplayMode", "0");
            nameTagItemsGreyWhenUsing = Boolean.parseBoolean(props.getProperty("nameTagItemsGreyWhenUsing", "true"));
            nameTagItemsShowMainHand = Boolean.parseBoolean(props.getProperty("nameTagItemsShowMainHand", "true"));
            nameTagItemsShowOffHand = Boolean.parseBoolean(props.getProperty("nameTagItemsShowOffHand", "true"));
            nameTagItemsShowTotemPop = Boolean.parseBoolean(props.getProperty("nameTagItemsShowTotemPop", "true"));
            nameTagItemsShowArmor = Boolean.parseBoolean(props.getProperty("nameTagItemsShowArmor", "true"));
            nameTagItemsShowDurability = Boolean.parseBoolean(props.getProperty("nameTagItemsShowDurability", "true"));
            nameTagItemsShowSelf = Boolean.parseBoolean(props.getProperty("nameTagItemsShowSelf", "false"));
            nameTagItemsOnlyFriends = Boolean.parseBoolean(props.getProperty("nameTagItemsOnlyFriends", "false"));
            nameTagItemsScale = pFloat(props, "nameTagItemsScale", "1.0");
            String friendList = props.getProperty("friends", "");
            if (!friendList.isEmpty()) {
               friends.clear();
               Collections.addAll(friends, friendList.split(","));
            }

            isCompassEnabled = Boolean.parseBoolean(props.getProperty("compassEnabled", "false"));
            freelookAutoContainer = Boolean.parseBoolean(props.getProperty("freelookAutoContainer", "false"));
            freelookAutoFollow = Boolean.parseBoolean(props.getProperty("freelookAutoFollow", "true"));
            tiltedGuis = Boolean.parseBoolean(props.getProperty("tiltedGuis", "false"));
            if (props.containsKey("isFreelookEnabled")) {
               isFreelookEnabled = Boolean.parseBoolean(props.getProperty("isFreelookEnabled"));
            }

            if (props.containsKey("isZoomEnabled")) {
               isZoomEnabled = Boolean.parseBoolean(props.getProperty("isZoomEnabled"));
            }

            for (String name : props.stringPropertyNames()) {
               if (name.startsWith("keybind_")) {
                  String mod = name.substring(8);
                  if (!mod.equals("Zoom") && !mod.equals("FreeLook")) {
                     moduleKeybinds.put(mod, Integer.parseInt(props.getProperty(name)));
                  }
               }
            }

            moduleKeybinds.remove("Zoom");
            moduleKeybinds.remove("FreeLook");
            if (props.containsKey("freelookKey")) {
               freelookKey = Integer.parseInt(props.getProperty("freelookKey"));
            }

            if (props.containsKey("freelookToggleMode")) {
               freelookToggleMode = Boolean.parseBoolean(props.getProperty("freelookToggleMode"));
            }

            if (props.containsKey("freelookShowOwnNametag")) {
               freelookShowOwnNametag = Boolean.parseBoolean(props.getProperty("freelookShowOwnNametag"));
            }

            if (props.containsKey("zoomKey")) {
               zoomKey = Integer.parseInt(props.getProperty("zoomKey"));
            }

            if (props.containsKey("zoomToggleMode")) {
               zoomToggleMode = Boolean.parseBoolean(props.getProperty("zoomToggleMode"));
            }

            if (props.containsKey("zoomLevel")) {
               zoomLevel = Double.parseDouble(props.getProperty("zoomLevel"));
            }

            if (props.containsKey("zoomScrollSensitivity")) {
               zoomScrollSensitivity = Double.parseDouble(props.getProperty("zoomScrollSensitivity"));
            }

            guiAnimationDurationMs = pInt(props, "guiAnimationDurationMs", "300");
            // Older configs stored the raw multiplier; the setting now displays value/1.7, so reset those once to the 1.7 default (shown as 1.0x).
            clickGuiScale = props.getProperty("clickGuiScaleV2") == null ? 1.7F : pFloat(props, "clickGuiScale", "1.7");
            guiType = Math.max(0, Math.min(5, pInt(props, "guiProfile", "0")));
            isArmorStatusEnabled = Boolean.parseBoolean(props.getProperty("isArmorStatusEnabled", "false"));
            sessionPlayTimeTicks = pLong(props, "sessionPlayTimeTicks", "0");
            isFullbrightEnabled = Boolean.parseBoolean(props.getProperty("isFullbrightEnabled", "false"));
            isBigItemsEnabled = Boolean.parseBoolean(props.getProperty("isBigItemsEnabled", "false"));
            isItemPhysicsEnabled = Boolean.parseBoolean(props.getProperty("isItemPhysicsEnabled", "false"));
            itemPhysicsRotationX = pFloat(props, "itemPhysicsRotationX", "90.0");
            itemPhysicsOffsetY = pFloat(props, "itemPhysicsOffsetY", "-0.1");
            itemPhysicsOffsetZ = pFloat(props, "itemPhysicsOffsetZ", "-0.2");
            itemPhysicsFallFlips = Boolean.parseBoolean(props.getProperty("itemPhysicsFallFlips", "true"));
            itemPhysicsFlipsPerBlock = pInt(props, "itemPhysicsFlipsPerBlock", "2");
            isPlayerModelEnabled = Boolean.parseBoolean(props.getProperty("isPlayerModelEnabled", "false"));
            playerModelScale = pFloat(props, "playerModelScale", "1.0");
            bigItemsItemIds = props.getProperty("bigItemsItemIds", "minecraft:golden_apple");
            bigItemsScale = pFloat(props, "bigItemsScale", "10.0");
            isLowHealthAlarmEnabled = Boolean.parseBoolean(props.getProperty("isLowHealthAlarmEnabled", "false"));
            lowHealthAlarmSound = Boolean.parseBoolean(props.getProperty("lowHealthAlarmSound", "true"));
            lowHealthAlarmText = Boolean.parseBoolean(props.getProperty("lowHealthAlarmText", "true"));
            lowHealthAlarmThreshold = pInt(props, "lowHealthAlarmThreshold", "10");
            lowHealthTotemThreshold = pInt(props, "lowHealthTotemThreshold", "1");
            lowHealthAlarmX = pInt(props, "lowHealthAlarmX", "10");
            lowHealthAlarmY = pInt(props, "lowHealthAlarmY", "10");
            lowHealthAlarmScale = pFloat(props, "lowHealthAlarmScale", "1.0");
            lowHealthUseThemeColor = Boolean.parseBoolean(props.getProperty("lowHealthUseThemeColor", "false"));
            isPotWarningEnabled = Boolean.parseBoolean(props.getProperty("isPotWarningEnabled", "false"));
            potWarnLowPots = Boolean.parseBoolean(props.getProperty("potWarnLowPots", "true"));
            potWarnPotThreshold = pInt(props, "potWarnPotThreshold", "3");
            potWarnLowEffects = Boolean.parseBoolean(props.getProperty("potWarnLowEffects", "true"));
            potWarnEffectThreshold = pInt(props, "potWarnEffectThreshold", "400");
            potWarnSound = Boolean.parseBoolean(props.getProperty("potWarnSound", "true"));
            potWarnShowText = Boolean.parseBoolean(props.getProperty("potWarnShowText", "true"));
            potWarnUseThemeColor = Boolean.parseBoolean(props.getProperty("potWarnUseThemeColor", "false"));
            potWarningX = pInt(props, "potWarningX", "10");
            potWarningY = pInt(props, "potWarningY", "30");
            potWarningScale = pFloat(props, "potWarningScale", "1.0");
            isDropPreventionEnabled = Boolean.parseBoolean(props.getProperty("isDropPreventionEnabled", "false"));
            dropPreventionItems = props.getProperty("dropPreventionItems", "minecraft:totem_of_undying");
            isHitColorEnabled = Boolean.parseBoolean(props.getProperty("isHitColorEnabled", "false"));
            hitColorApplyToSelf = Boolean.parseBoolean(props.getProperty("hitColorApplyToSelf", "true"));
            hitColorApplyToArmor = Boolean.parseBoolean(props.getProperty("hitColorApplyToArmor", "true"));
            hitColorApplyToArmorStands = Boolean.parseBoolean(props.getProperty("hitColorApplyToArmorStands", "false"));
            hitColorRed = pInt(props, "hitColorRed", "255");
            hitColorGreen = pInt(props, "hitColorGreen", "0");
            hitColorBlue = pInt(props, "hitColorBlue", "0");
            hitColorAlpha = pInt(props, "hitColorAlpha", "153");
            hitColorDuration = pInt(props, "hitColorDuration", "10");
            isHurtTimeEnabled = Boolean.parseBoolean(props.getProperty("isHurtTimeEnabled", "false"));
            isRobbedCheckEnabled = Boolean.parseBoolean(props.getProperty("isRobbedCheckEnabled", "false"));
            robbedShowAdded = Boolean.parseBoolean(props.getProperty("robbedShowAdded", "false"));
            isCustomHotbarEnabled = Boolean.parseBoolean(props.getProperty("isCustomHotbarEnabled", "false"));
            customHotbarStyleSlots = Boolean.parseBoolean(props.getProperty("customHotbarStyleSlots", "true"));
            customHotbarOpacity = pInt(props, "customHotbarOpacity", "80");
            customHotbarStyle = pInt(props, "customHotbarStyle", "1");
            customHotbarKeybinds = Boolean.parseBoolean(props.getProperty("customHotbarKeybinds", "true"));
            customHotbarSmooth = Boolean.parseBoolean(props.getProperty("customHotbarSmooth", "true"));
            customHotbarTotals = Boolean.parseBoolean(props.getProperty("customHotbarTotals", "true"));
            customHotbarDurabilityWarn = Boolean.parseBoolean(props.getProperty("customHotbarDurabilityWarn", "true"));
            customHotbarShowOffhand = Boolean.parseBoolean(props.getProperty("customHotbarShowOffhand", "false"));
            customHotbarDamageTrail = Boolean.parseBoolean(props.getProperty("customHotbarDamageTrail", "true"));
            customHotbarThemeBars = Boolean.parseBoolean(props.getProperty("customHotbarThemeBars", "false"));
            inventoryRecipeRight = Boolean.parseBoolean(props.getProperty("inventoryRecipeRight", "false"));
            isHotbarKeysEnabled = Boolean.parseBoolean(props.getProperty("isHotbarKeysEnabled", "false"));
            hotbarKeysScale = pFloat(props, "hotbarKeysScale", "0.7");
            hotbarKeysColor = pInt(props, "hotbarKeysColor", "16777215");
            hotbarKeysShadow = Boolean.parseBoolean(props.getProperty("hotbarKeysShadow", "true"));
            chatPeekKey = pInt(props, "chatPeekKey", "90");
            chatPeekMode = pInt(props, "chatPeekMode", "0");
            chatPeekOpacity = pInt(props, "chatPeekOpacity", "80");
            isChatMessageHeadsEnabled = Boolean.parseBoolean(props.getProperty("isChatMessageHeadsEnabled", "false"));
            isContainerSearchEnabled = Boolean.parseBoolean(props.getProperty("isContainerSearchEnabled", "true"));
            containerSearchDarkness = pInt(props, "containerSearchDarkness", "75");
            isHealCounterEnabled = Boolean.parseBoolean(props.getProperty("isHealCounterEnabled", "false"));
            healCounterPotions = Boolean.parseBoolean(props.getProperty("healCounterPotions", "true"));
            healCounterSoups = Boolean.parseBoolean(props.getProperty("healCounterSoups", "true"));
            healCounterHideEmpty = Boolean.parseBoolean(props.getProperty("healCounterHideEmpty", "false"));
            healCounterTheme = pInt(props, "healCounterTheme", "0");
            healCounterOpacity = pInt(props, "healCounterOpacity", "60");
            healCounterX = pInt(props, "healCounterX", "10");
            healCounterY = pInt(props, "healCounterY", "200");
            healCounterScale = pFloat(props, "healCounterScale", "1.0");
            isItemNotifEnabled = Boolean.parseBoolean(props.getProperty("isItemNotifEnabled", "false"));
            itemNotifIcon = Boolean.parseBoolean(props.getProperty("itemNotifIcon", "true"));
            itemNotifName = Boolean.parseBoolean(props.getProperty("itemNotifName", "true"));
            itemNotifAmount = Boolean.parseBoolean(props.getProperty("itemNotifAmount", "true"));
            itemNotifEnchants = Boolean.parseBoolean(props.getProperty("itemNotifEnchants", "true"));
            itemNotifDurability = Boolean.parseBoolean(props.getProperty("itemNotifDurability", "true"));
            itemNotifMerge = Boolean.parseBoolean(props.getProperty("itemNotifMerge", "true"));
            itemNotifDuration = pInt(props, "itemNotifDuration", "3");
            itemNotifMax = pInt(props, "itemNotifMax", "5");
            itemNotifTheme = pInt(props, "itemNotifTheme", "0");
            itemNotifAnimation = pInt(props, "itemNotifAnimation", "0");
            itemNotifOpacity = pInt(props, "itemNotifOpacity", "75");
            itemNotifX = pInt(props, "itemNotifX", "10");
            itemNotifY = pInt(props, "itemNotifY", "160");
            itemNotifScale = pFloat(props, "itemNotifScale", "1.0");
            isActionDelayEnabled = Boolean.parseBoolean(props.getProperty("isActionDelayEnabled", "false"));
            actionDelayPlace = Boolean.parseBoolean(props.getProperty("actionDelayPlace", "true"));
            actionDelayBreak = Boolean.parseBoolean(props.getProperty("actionDelayBreak", "true"));
            actionDelayAttack = Boolean.parseBoolean(props.getProperty("actionDelayAttack", "true"));
            actionDelayUse = Boolean.parseBoolean(props.getProperty("actionDelayUse", "true"));
            actionDelayMode = pInt(props, "actionDelayMode", "2");
            actionDelayTheme = pInt(props, "actionDelayTheme", "0");
            actionDelayAnimation = pInt(props, "actionDelayAnimation", "1");
            actionDelayMaxHistory = pInt(props, "actionDelayMaxHistory", "4");
            actionDelayFadeDelay = pInt(props, "actionDelayFadeDelay", "10");
            actionDelayOpacity = pInt(props, "actionDelayOpacity", "50");
            actionDelayDynamicColors = Boolean.parseBoolean(props.getProperty("actionDelayDynamicColors", "false"));
            actionDelayIcons = Boolean.parseBoolean(props.getProperty("actionDelayIcons", "true"));
            actionDelayLabels = Boolean.parseBoolean(props.getProperty("actionDelayLabels", "true"));
            actionDelayX = pInt(props, "actionDelayX", "10");
            actionDelayY = pInt(props, "actionDelayY", "260");
            actionDelayScale = pFloat(props, "actionDelayScale", "0.8");
            isGroundDistEnabled = Boolean.parseBoolean(props.getProperty("isGroundDistEnabled", "false"));
            groundDistOnlyInAir = Boolean.parseBoolean(props.getProperty("groundDistOnlyInAir", "false"));
            groundDistLabel = Boolean.parseBoolean(props.getProperty("groundDistLabel", "true"));
            groundDistColors = Boolean.parseBoolean(props.getProperty("groundDistColors", "true"));
            groundDistDecimals = pInt(props, "groundDistDecimals", "1");
            groundDistTheme = pInt(props, "groundDistTheme", "0");
            groundDistOpacity = pInt(props, "groundDistOpacity", "60");
            groundDistX = pInt(props, "groundDistX", "10");
            groundDistY = pInt(props, "groundDistY", "230");
            groundDistScale = pFloat(props, "groundDistScale", "1.0");
            hurtTimeColor = pInt(props, "hurtTimeColor", String.valueOf(0x8A2BE2));
            hurtTimeAlpha = pInt(props, "hurtTimeAlpha", "160");
            hurtTimePlayers = Boolean.parseBoolean(props.getProperty("hurtTimePlayers", "true"));
            hurtTimeMobs = Boolean.parseBoolean(props.getProperty("hurtTimeMobs", "true"));
            hurtTimeSelf = Boolean.parseBoolean(props.getProperty("hurtTimeSelf", "false"));
            hurtTimeArmor = Boolean.parseBoolean(props.getProperty("hurtTimeArmor", "true"));
            isHandShaderEnabled = Boolean.parseBoolean(props.getProperty("isHandShaderEnabled", "false"));
            handShaderColor = pInt(props, "handShaderColor", String.valueOf(0x3C8CFF));
            handShaderAlpha = pInt(props, "handShaderAlpha", "150");
            handShaderTextured = Boolean.parseBoolean(props.getProperty("handShaderTextured", "false"));
            handShaderGradient = Boolean.parseBoolean(props.getProperty("handShaderGradient", "true"));
            handShaderColor2 = pInt(props, "handShaderColor2", String.valueOf(0xA6E4FF));
            handShaderOutline = Boolean.parseBoolean(props.getProperty("handShaderOutline", "true"));
            handShaderLineWidth = pFloat(props, "handShaderLineWidth", "1.5");
            handShaderArm = Boolean.parseBoolean(props.getProperty("handShaderArm", "true"));
            handShaderItems = Boolean.parseBoolean(props.getProperty("handShaderItems", "true"));
            handShaderRainbow = Boolean.parseBoolean(props.getProperty("handShaderRainbow", "false"));
            handShaderStyle = Math.max(0, Math.min(com.voidcyan.client.module.PlayerShaderFill.STYLES.length - 1, pInt(props, "handShaderStyle", "0")));
            isPlayerShaderEnabled = Boolean.parseBoolean(props.getProperty("isPlayerShaderEnabled", "false"));
            guiAtmosphere = pInt(props, "guiAtmosphere", "1");
            // Older configs had no switch: the 3D type always showed its backdrop.
            guiAtmosphereEnabled = Boolean.parseBoolean(props.getProperty("guiAtmosphereEnabled", String.valueOf(guiType == 3)));
            guiCursorLight = Boolean.parseBoolean(props.getProperty("guiCursorLight", "true"));
            guiParallax = Boolean.parseBoolean(props.getProperty("guiParallax", "true"));
            guiCursorLightColor = pInt(props, "guiCursorLightColor", "-1");
            guiEnvironment = Math.max(0, Math.min(7, pInt(props, "guiEnvironment", "0")));
            guiAtmoOpacity = Math.max(0, Math.min(100, pInt(props, "guiAtmoOpacity", "100")));
            guiEnvOpacity = Math.max(0, Math.min(100, pInt(props, "guiEnvOpacity", "100")));
            guiCardOpacity = Math.max(0, Math.min(100, pInt(props, "guiCardOpacity", "58")));
            isWorldEnvEnabled = Boolean.parseBoolean(props.getProperty("isWorldEnvEnabled", "false"));
            worldEnvType = pInt(props, "worldEnvType", "1");
            worldEnvRate = Math.max(1, Math.min(100, pInt(props, "worldEnvRate", "30")));
            worldEnvRadius = pInt(props, "worldEnvRadius", "14");
            // Old configs had a Fog on/off switch: on becomes Custom, off becomes Auto
            worldEnvFogMode = props.containsKey("worldEnvFogMode") ? Math.max(0, Math.min(2, pInt(props, "worldEnvFogMode", "1")))
               : Boolean.parseBoolean(props.getProperty("worldEnvFog", "false")) ? 2 : 1;
            worldEnvWind = Math.max(0, Math.min(100, pInt(props, "worldEnvWind", "30")));
            worldEnvSize = Math.max(25, Math.min(300, pInt(props, "worldEnvSize", "100")));
            worldEnvSounds = Boolean.parseBoolean(props.getProperty("worldEnvSounds", "true"));
            worldEnvPuddles = Boolean.parseBoolean(props.getProperty("worldEnvPuddles", "true"));
            worldEnvFogRadius = Math.max(4, Math.min(512, pInt(props, "worldEnvFogRadius", "48")));
            worldEnvFogColor = pInt(props, "worldEnvFogColor", String.valueOf(0xC9B8D6));
            playerShaderColor = pInt(props, "playerShaderColor", String.valueOf(0xFF9A3C));
            playerShaderSelf = Boolean.parseBoolean(props.getProperty("playerShaderSelf", "false"));
            playerShaderRainbow = Boolean.parseBoolean(props.getProperty("playerShaderRainbow", "false"));
            playerShaderRange = Math.max(1, Math.min(PLAYER_SHADER_ANY, pInt(props, "playerShaderRange", String.valueOf(PLAYER_SHADER_ANY))));
            customHitboxRange = pInt(props, "customHitboxRange", "20");
            isTotemPopColorEnabled = Boolean.parseBoolean(props.getProperty("isTotemPopColorEnabled", "false"));
            totemPopColorDetectSelf = Boolean.parseBoolean(props.getProperty("totemPopColorDetectSelf", "true"));
            totemPopColorDetectOthers = Boolean.parseBoolean(props.getProperty("totemPopColorDetectOthers", "true"));
            totemPopColorApplyToArmor = Boolean.parseBoolean(props.getProperty("totemPopColorApplyToArmor", "true"));
            totemPopColorApplyToArmorStands = Boolean.parseBoolean(props.getProperty("totemPopColorApplyToArmorStands", "false"));
            totemPopColorRed = pInt(props, "totemPopColorRed", "255");
            totemPopColorGreen = pInt(props, "totemPopColorGreen", "215");
            totemPopColorBlue = pInt(props, "totemPopColorBlue", "0");
            totemPopColorAlpha = pInt(props, "totemPopColorAlpha", "153");
            totemPopColorDuration = pInt(props, "totemPopColorDuration", "20");
            isDamageColorEnabled = Boolean.parseBoolean(props.getProperty("isDamageColorEnabled", "false"));
            damageColorApplyToSelf = Boolean.parseBoolean(props.getProperty("damageColorApplyToSelf", "true"));
            damageColorApplyToPlayers = Boolean.parseBoolean(props.getProperty("damageColorApplyToPlayers", "false"));
            damageColorApplyToEntities = Boolean.parseBoolean(props.getProperty("damageColorApplyToEntities", "false"));
            damageColorApplyToArmor = Boolean.parseBoolean(props.getProperty("damageColorApplyToArmor", "true"));
            damageColorApplyToArmorStands = Boolean.parseBoolean(props.getProperty("damageColorApplyToArmorStands", "false"));
            damageColorRed = pInt(props, "damageColorRed", "255");
            damageColorGreen = pInt(props, "damageColorGreen", "0");
            damageColorBlue = pInt(props, "damageColorBlue", "0");
            damageColorAlpha = pInt(props, "damageColorAlpha", "100");
            damageColorDuration = pInt(props, "damageColorDuration", "10");
            hitboxCornersOnly = Boolean.parseBoolean(props.getProperty("hitboxCornersOnly", "false"));
            hitboxCornerLength = pFloat(props, "hitboxCornerLength", "0.25");
            isViewModelEnabled = Boolean.parseBoolean(props.getProperty("isViewModelEnabled", "false"));
            isMainHandViewModelEnabled = Boolean.parseBoolean(props.getProperty("vmMainHandOn", "true"));
            isOffHandViewModelEnabled = Boolean.parseBoolean(props.getProperty("vmOffHandOn", "true"));
            mainHandGlobal = VoidCyanClient.ViewModelSettings.deserialize(props.getProperty("mainHandGlobal", "true,0,0,0,0,0,0,1"));
            offHandGlobal = VoidCyanClient.ViewModelSettings.deserialize(props.getProperty("offHandGlobal", "true,0,0,0,0,0,0,1"));
            mainHandItemOverrides.clear();

            for (String key : props.stringPropertyNames()) {
               if (key.startsWith("vmMain_")) {
                  String itemId = key.substring(7);
                  mainHandItemOverrides.put(itemId, VoidCyanClient.ViewModelSettings.deserialize(props.getProperty(key)));
               } else if (key.startsWith("vmOff_")) {
                  String itemId = key.substring(6);
                  offHandItemOverrides.put(itemId, VoidCyanClient.ViewModelSettings.deserialize(props.getProperty(key)));
               }
            }

            isItemAnimationsEnabled = Boolean.parseBoolean(props.getProperty("isItemAnimationsEnabled", "false"));
            itemAnimationMode = pInt(props, "itemAnimationMode", "0");
            itemAnimationSwingDuration = Math.max(25, Math.min(300, pInt(props, "itemAnimationSwingDuration", "100")));
            customSwingPitch = pFloat(props, "customSwingPitch", "-20.0");
            customSwingYaw = pFloat(props, "customSwingYaw", "-40.0");
            customSwingRoll = pFloat(props, "customSwingRoll", "20.0");
            isCustomFovEnabled = Boolean.parseBoolean(props.getProperty("isCustomFovEnabled", "false"));
            customFov = pInt(props, "customFov", "110");
            isComboCounterEnabled = Boolean.parseBoolean(props.getProperty("isComboCounterEnabled", "false"));
            comboCounterX = pInt(props, "comboCounterX", "10");
            comboCounterY = pInt(props, "comboCounterY", "250");
            comboCounterScale = pFloat(props, "comboCounterScale", "1.0");
            comboResetKeybind = pInt(props, "comboResetKeybind", "0");
            comboTimeout = pInt(props, "comboTimeout", "2000");
            comboVersion = pInt(props, "comboVersion", "0");
            isPingDisplayEnabled = Boolean.parseBoolean(props.getProperty("isPingDisplayEnabled", "false"));
            pingDisplayX = pInt(props, "pingDisplayX", "10");
            pingDisplayY = pInt(props, "pingDisplayY", "280");
            pingDisplayScale = pFloat(props, "pingDisplayScale", "1.0");
            isActionBarEnabled = Boolean.parseBoolean(props.getProperty("isActionBarEnabled", "false"));
            actionBarX = pInt(props, "actionBarX", "130");
            actionBarY = pInt(props, "actionBarY", "310");
            actionBarScale = pFloat(props, "actionBarScale", "1.0");
            isHurtcamEnabled = Boolean.parseBoolean(props.getProperty("isHurtcamEnabled", "true"));
            isPumpkinEnabled = Boolean.parseBoolean(props.getProperty("isPumpkinEnabled", "true"));
            isWaterFogEnabled = Boolean.parseBoolean(props.getProperty("isWaterFogEnabled", "true"));
            isPortalEnabled = Boolean.parseBoolean(props.getProperty("isPortalEnabled", "true"));
            isFireEnabled = Boolean.parseBoolean(props.getProperty("isFireEnabled", "true"));
            isParticlesEnabled = Boolean.parseBoolean(props.getProperty("isParticlesEnabled", "true"));
            isExplosionParticlesEnabled = Boolean.parseBoolean(props.getProperty("isExplosionParticlesEnabled", "true"));
            isPotionParticlesEnabled = Boolean.parseBoolean(props.getProperty("isPotionParticlesEnabled", "true"));
            isCriticalParticlesEnabled = Boolean.parseBoolean(props.getProperty("isCriticalParticlesEnabled", "true"));
            isDamageParticlesEnabled = Boolean.parseBoolean(props.getProperty("isDamageParticlesEnabled", "true"));
            isChatHeadsEnabled = Boolean.parseBoolean(props.getProperty("isChatHeadsEnabled", "false"));
            isShulkerPreviewEnabled = Boolean.parseBoolean(props.getProperty("isShulkerPreviewEnabled", "false"));
            shulkerPreviewKey = pInt(props, "shulkerPreviewKey", "340");
            shulkerPreviewNeedKey = Boolean.parseBoolean(props.getProperty("shulkerPreviewHoldOnly", "true"));
            shulkerPreviewLockKey = pInt(props, "shulkerPreviewLockKey", "341");
            isChatModuleEnabled = Boolean.parseBoolean(props.getProperty("isChatModuleEnabled", "false"));
            chatEditHud = Boolean.parseBoolean(props.getProperty("chatEditHud", "false"));
            chatHudX = pInt(props, "chatHudX", "2");
            chatHudY = pInt(props, "chatHudY", "-1");
            chatHudScale = Math.max(0.4F, Math.min(4.0F, pFloat(props, "chatHudScale", "1.6")));
            isChatUnlimitedHistoryEnabled = Boolean.parseBoolean(props.getProperty("isChatUnlimitedHistoryEnabled", "false"));
            isChatRangeFilterEnabled = Boolean.parseBoolean(props.getProperty("isChatRangeFilterEnabled", "false"));
            chatRangeFilterDistance = Math.max(1, Math.min(256, pInt(props, "chatRangeFilterDistance", "64")));
            isChatBubblesEnabled = Boolean.parseBoolean(props.getProperty("isChatBubblesEnabled", "false"));
            isChatRepeatCompactEnabled = Boolean.parseBoolean(props.getProperty("isChatRepeatCompactEnabled", "false"));
            chatRepeatCountColor = pInt(props, "chatRepeatCountColor", "11184810");
            isHarmfulWordFilterEnabled = Boolean.parseBoolean(props.getProperty("isHarmfulWordFilterEnabled", "false"));
            harmfulWordsList = props.getProperty("harmfulWordsList", "");
            isNotificationsEnabled = Boolean.parseBoolean(props.getProperty("isNotificationsEnabled", "true"));
            isAppleSkinEnabled = Boolean.parseBoolean(props.getProperty("isAppleSkinEnabled", "false"));
            isNotificationsAnimEnabled = Boolean.parseBoolean(props.getProperty("isNotificationsAnimEnabled", "true"));

            try {
               notificationsAnimDirection = pInt(props, "notificationsAnimDirection", "0");
            } catch (Exception var9) {
            }

            notificationsX = pInt(props, "notificationsX", "10");
            notificationsY = pInt(props, "notificationsY", "100");
            notificationsScale = pFloat(props, "notificationsScale", "1.0");
            isSpeedDisplayEnabled = Boolean.parseBoolean(props.getProperty("isSpeedDisplayEnabled", "false"));
            speedDisplayX = pInt(props, "speedDisplayX", "10");
            speedDisplayY = pInt(props, "speedDisplayY", "10");
            speedDisplayScale = pFloat(props, "speedDisplayScale", "1.0");
            isBiomeDisplayEnabled = Boolean.parseBoolean(props.getProperty("isBiomeDisplayEnabled", "false"));
            biomeDisplayX = pInt(props, "biomeDisplayX", "10");
            biomeDisplayY = pInt(props, "biomeDisplayY", "10");
            biomeDisplayScale = pFloat(props, "biomeDisplayScale", "1.0");
            isEntityCounterEnabled = Boolean.parseBoolean(props.getProperty("isEntityCounterEnabled", "false"));
            entityCounterX = pInt(props, "entityCounterX", "10");
            entityCounterY = pInt(props, "entityCounterY", "400");
            entityCounterScale = pFloat(props, "entityCounterScale", "1.0");
            entityCounterCurrentChunkOnly = Boolean.parseBoolean(props.getProperty("entityCounterCurrentChunkOnly", "false"));
            entityCounterShowPlayers = Boolean.parseBoolean(props.getProperty("entityCounterShowPlayers", "true"));
            entityCounterShowHostile = Boolean.parseBoolean(props.getProperty("entityCounterShowHostile", "true"));
            entityCounterShowAnimals = Boolean.parseBoolean(props.getProperty("entityCounterShowAnimals", "true"));
            entityCounterShowItems = Boolean.parseBoolean(props.getProperty("entityCounterShowItems", "true"));
            entityCounterShowTotal = Boolean.parseBoolean(props.getProperty("entityCounterShowTotal", "true"));
            isDonutRegionsEnabled = Boolean.parseBoolean(props.getProperty("isDonutRegionsEnabled", "false"));
            donutRegionsX = pInt(props, "donutRegionsX", "10");
            donutRegionsY = pInt(props, "donutRegionsY", "10");
            donutRegionsScale = pFloat(props, "donutRegionsScale", "1.0");
            donutRegionsShowLegend = Boolean.parseBoolean(props.getProperty("donutRegionsShowLegend", "true"));
            donutRegionsShowCoords = Boolean.parseBoolean(props.getProperty("donutRegionsShowCoords", "true"));
            isIrlClockEnabled = Boolean.parseBoolean(props.getProperty("isIrlClockEnabled", "false"));
            isIrlDateEnabled = Boolean.parseBoolean(props.getProperty("isIrlDateEnabled", "false"));
            isIrlClock24Hour = Boolean.parseBoolean(props.getProperty("isIrlClock24Hour", "false"));
            irlClockX = pInt(props, "irlClockX", "10");
            irlClockY = pInt(props, "irlClockY", "10");
            irlClockScale = pFloat(props, "irlClockScale", "1.0");
            isTotemCounterEnabled = Boolean.parseBoolean(props.getProperty("isTotemCounterEnabled", "false"));
            totemCounterX = pInt(props, "totemCounterX", "10");
            totemCounterY = pInt(props, "totemCounterY", "10");
            totemCounterScale = pFloat(props, "totemCounterScale", "1.0");
            isArrayListEnabled = Boolean.parseBoolean(props.getProperty("isArrayListEnabled", "false"));
            arrayListSortMode = pInt(props, "arrayListSortMode", "0");
            arrayListX = pInt(props, "arrayListX", "320");
            arrayListY = pInt(props, "arrayListY", "50");
            arrayListScale = pFloat(props, "arrayListScale", "1.0");
            arrayListBackground = Boolean.parseBoolean(props.getProperty("arrayListBackground", "true"));
            isArrowCounterEnabled = Boolean.parseBoolean(props.getProperty("isArrowCounterEnabled", "false"));
            arrowCounterX = pInt(props, "arrowCounterX", "10");
            arrowCounterY = pInt(props, "arrowCounterY", "10");
            arrowCounterScale = pFloat(props, "arrowCounterScale", "1.0");
            isReachDisplayEnabled = Boolean.parseBoolean(props.getProperty("isReachDisplayEnabled", "false"));
            reachDisplayX = pInt(props, "reachDisplayX", "10");
            reachDisplayY = pInt(props, "reachDisplayY", "10");
            reachDisplayScale = pFloat(props, "reachDisplayScale", "1.0");
            isServerInfoEnabled = Boolean.parseBoolean(props.getProperty("isServerInfoEnabled", "false"));
            serverInfoX = pInt(props, "serverInfoX", "10");
            serverInfoY = pInt(props, "serverInfoY", "300");
            serverInfoScale = pFloat(props, "serverInfoScale", "1.0");
            isPackDisplayEnabled = Boolean.parseBoolean(props.getProperty("isPackDisplayEnabled", "false"));
            packDisplayX = pInt(props, "packDisplayX", "10");
            packDisplayY = pInt(props, "packDisplayY", "310");
            packDisplayScale = pFloat(props, "packDisplayScale", "1.0");
            isBlockIndicatorEnabled = Boolean.parseBoolean(props.getProperty("isBlockIndicatorEnabled", "false"));
            blockIndicatorX = pInt(props, "blockIndicatorX", "10");
            blockIndicatorY = pInt(props, "blockIndicatorY", "340");
            blockIndicatorScale = pFloat(props, "blockIndicatorScale", "1.0");
            BlockIndicatorManager.load(props);
            com.voidcyan.client.module.ChatPlus.load(props);
            com.voidcyan.client.module.SuppliesHud.load(props);
            com.voidcyan.client.module.ElytraHud.load(props);
            com.voidcyan.client.module.PopTags.load(props);
            com.voidcyan.client.module.ShieldTimer.load(props);
            com.voidcyan.client.module.KillFeed.load(props);
            com.voidcyan.client.module.KillStreak.load(props);
            com.voidcyan.client.module.LightLevelOverlay.load(props);
            com.voidcyan.client.module.SessionRecap.load(props);
            isCustomCrosshairEnabled = Boolean.parseBoolean(props.getProperty("isCustomCrosshairEnabled", "false"));
            crosshairStyle = pInt(props, "crosshairStyle", "0");
            crosshairPixels = props.getProperty("crosshairPixels", "");
            crosshairElytra = Boolean.parseBoolean(props.getProperty("crosshairElytra", "true"));
            com.voidcyan.client.module.CrosshairTargets.load(props);
            crosshairRed = pInt(props, "crosshairRed", "255");
            crosshairGreen = pInt(props, "crosshairGreen", "255");
            crosshairBlue = pInt(props, "crosshairBlue", "255");
            crosshairAlpha = pInt(props, "crosshairAlpha", "255");
            crosshairSize = pInt(props, "crosshairSize", "5");
            crosshairThickness = pInt(props, "crosshairThickness", "1");
            crosshairDot = Boolean.parseBoolean(props.getProperty("crosshairDot", "false"));
            isCustomF3Enabled = Boolean.parseBoolean(props.getProperty("isCustomF3Enabled", "false"));
            isDeathInfoEnabled = Boolean.parseBoolean(props.getProperty("isDeathInfoEnabled", "false"));
            deathInfoShowOnScreen = Boolean.parseBoolean(props.getProperty("deathInfoShowOnScreen", "true"));
            deathInfoX = pInt(props, "deathInfoX", "10");
            deathInfoY = pInt(props, "deathInfoY", "370");
            deathInfoScale = pFloat(props, "deathInfoScale", "1.0");
            lastDeathX = pInt(props, "lastDeathX", "0");
            lastDeathY = pInt(props, "lastDeathY", "0");
            lastDeathZ = pInt(props, "lastDeathZ", "0");
            lastDeathDimension = props.getProperty("lastDeathDimension", "");
            lastDeathTime = pLong(props, "lastDeathTime", "0");
            hasDeathInfo = Boolean.parseBoolean(props.getProperty("hasDeathInfo", "false"));
            isWaypointsEnabled = Boolean.parseBoolean(props.getProperty("isWaypointsEnabled", "false"));
            waypointBeams = Boolean.parseBoolean(props.getProperty("waypointBeams", "true"));
            waypointHighlight = Boolean.parseBoolean(props.getProperty("waypointHighlight", "true"));
            waypointAnimate = Boolean.parseBoolean(props.getProperty("waypointAnimate", "true"));
            waypointMarkers = Boolean.parseBoolean(props.getProperty("waypointMarkers", "true"));
            waypointArrows = Boolean.parseBoolean(props.getProperty("waypointArrows", "true"));
            waypointNames = Boolean.parseBoolean(props.getProperty("waypointNames", "true"));
            waypointCoordsOnLook = Boolean.parseBoolean(props.getProperty("waypointCoordsOnLook", "true"));
            waypointOnlyLook = Boolean.parseBoolean(props.getProperty("waypointOnlyLook", "true"));
            waypointMarkerScale = Math.max(50, Math.min(200, pInt(props, "waypointMarkerScale", "100")));
            waypointBeamWidth = Math.max(50, Math.min(300, pInt(props, "waypointBeamWidth", "100")));
            waypointMaxDistance = Math.max(0, pInt(props, "waypointMaxDistance", "0"));
            isTpsDisplayEnabled = Boolean.parseBoolean(props.getProperty("isTpsDisplayEnabled", "false"));
            tpsDisplayX = pInt(props, "tpsDisplayX", "10");
            tpsDisplayY = pInt(props, "tpsDisplayY", "400");
            tpsDisplayScale = pFloat(props, "tpsDisplayScale", "1.0");
            isStopwatchEnabled = Boolean.parseBoolean(props.getProperty("isStopwatchEnabled", "false"));
            stopwatchRunning = Boolean.parseBoolean(props.getProperty("stopwatchRunning", "true"));
            stopwatchKey = pInt(props, "stopwatchKey", "0");
            stopwatchX = pInt(props, "stopwatchX", "10");
            stopwatchY = pInt(props, "stopwatchY", "50");
            stopwatchScale = pFloat(props, "stopwatchScale", "1.0");
            stopwatchBackground = Boolean.parseBoolean(props.getProperty("stopwatchBackground", "true"));
            isTextHudEnabled = Boolean.parseBoolean(props.getProperty("isTextHudEnabled", "false"));
            textHudString = props.getProperty("textHudString", "Custom Text");
            textHudTextColor = Integer.parseInt(props.getProperty("textHudTextColor", String.valueOf(16777215)));
            textHudBgColor = pInt(props, "textHudBgColor", "0");
            textHudBgAlpha = pInt(props, "textHudBgAlpha", "128");
            com.voidcyan.client.module.HudBox.load(props);
            com.voidcyan.client.module.HudAlign.load(props);
            textHudX = pInt(props, "textHudX", "10");
            textHudY = pInt(props, "textHudY", "10");
            textHudScale = pFloat(props, "textHudScale", "1.0");
            isWatermarkEnabled = Boolean.parseBoolean(props.getProperty("isWatermarkEnabled", "true"));
            watermarkX = pInt(props, "watermarkX", "10");
            watermarkY = pInt(props, "watermarkY", "10");
            watermarkScale = pFloat(props, "watermarkScale", "1.0");
            watermarkAnimatedColor = Boolean.parseBoolean(props.getProperty("watermarkAnimatedColor", "true"));
            watermarkUseThemeColor = Boolean.parseBoolean(props.getProperty("watermarkUseThemeColor", "true"));
            watermarkCustomColor = pInt(props, "watermarkCustomColor", "16777215");
            watermarkCorner = pInt(props, "watermarkCorner", "1");
            menuLogoCorner = pInt(props, "menuLogoCorner", "4");
            isKeybindsDisplayEnabled = Boolean.parseBoolean(props.getProperty("isKeybindsDisplayEnabled", "false"));
            keybindsHudX = pInt(props, "keybindsHudX", "10");
            keybindsHudY = pInt(props, "keybindsHudY", "100");
            keybindsHudScale = pFloat(props, "keybindsHudScale", "1.0");
            isFpsGraphEnabled = Boolean.parseBoolean(props.getProperty("isFpsGraphEnabled", "false"));
            fpsGraphX = pInt(props, "fpsGraphX", "320");
            fpsGraphY = pInt(props, "fpsGraphY", "50");
            fpsGraphScale = pFloat(props, "fpsGraphScale", "1.0");
            showFpsAvg = Boolean.parseBoolean(props.getProperty("showFpsAvg", "true"));
            showFpsMinMax = Boolean.parseBoolean(props.getProperty("showFpsMinMax", "true"));
            showFps1Percent = Boolean.parseBoolean(props.getProperty("showFps1Percent", "true"));
            showFps01Percent = Boolean.parseBoolean(props.getProperty("showFps01Percent", "true"));
            fpsGraphBackground = Boolean.parseBoolean(props.getProperty("fpsGraphBackground", "true"));
            isTotemTraceEnabled = Boolean.parseBoolean(props.getProperty("isTotemTraceEnabled", "false"));
            totemTraceDuration = pInt(props, "totemTraceDuration", "10");
            totemTraceColorRed = pInt(props, "totemTraceColorRed", "0");
            totemTraceColorGreen = pInt(props, "totemTraceColorGreen", "255");
            totemTraceColorBlue = pInt(props, "totemTraceColorBlue", "0");
            totemTraceColorAlpha = pInt(props, "totemTraceColorAlpha", "255");
            totemTraceShowColor = Boolean.parseBoolean(props.getProperty("totemTraceShowColor", "true"));
            totemTraceShowArmor = Boolean.parseBoolean(props.getProperty("totemTraceShowArmor", "true"));
            totemTraceDetectSelf = Boolean.parseBoolean(props.getProperty("totemTraceDetectSelf", "true"));
            totemTraceDetectOthers = Boolean.parseBoolean(props.getProperty("totemTraceDetectOthers", "true"));
            isPlayerTrailEnabled = Boolean.parseBoolean(props.getProperty("isPlayerTrailEnabled", "false"));
            playerTrailShowSelf = Boolean.parseBoolean(props.getProperty("playerTrailShowSelf", "true"));
            playerTrailShowOthers = Boolean.parseBoolean(props.getProperty("playerTrailShowOthers", "true"));
            playerTrailColor = pInt(props, "playerTrailColor", "65280");
            playerTrailColorR = pInt(props, "playerTrailColorR", "0");
            playerTrailColorG = pInt(props, "playerTrailColorG", "255");
            playerTrailColorB = pInt(props, "playerTrailColorB", "0");
            playerTrailDuration = pFloat(props, "playerTrailDuration", "5.0");
            playerTrailAnchor = Math.max(0, Math.min(2, pInt(props, "playerTrailAnchor", "1")));
            playerTrailStyle = Math.max(0, pInt(props, "playerTrailStyle", "0"));
            playerTrailHideTeleports = Boolean.parseBoolean(props.getProperty("playerTrailHideTeleports", "true"));
            playerTrailTeleportDistance = Math.max(2, Math.min(64, pInt(props, "playerTrailTeleportDistance", "5")));
            playerTrailClearOnTeleport = Boolean.parseBoolean(props.getProperty("playerTrailClearOnTeleport", "false"));
            StopwatchManager.load(props);
            isTntTimerEnabled = Boolean.parseBoolean(props.getProperty("isTntTimerEnabled", "false"));
            TntTimerRenderer.maxDistance = pInt(props, "tntTimerMaxDistance", "64");
            isTimeChangerEnabled = Boolean.parseBoolean(props.getProperty("isTimeChangerEnabled", "false"));
            customTime = pLong(props, "customTime", "6000");
            isAttackHudEnabled = Boolean.parseBoolean(props.getProperty("isAttackHudEnabled", "false"));
            attackHudMode = pInt(props, "attackHudMode", "0");
            attackHudSize = pInt(props, "attackHudSize", "32");
            attackHudX = pInt(props, "attackHudX", "10");
            attackHudY = pInt(props, "attackHudY", "10");

            try {
            } catch (Exception var8) {
            }

            allTimeKills = pInt(props, "allTimeKills", "0");
            allTimeDeaths = pInt(props, "allTimeDeaths", "0");
            allTimeCrystalDeaths = pInt(props, "allTimeCrystalDeaths", "0");
            allTimePops = pInt(props, "allTimePops", "0");
            allTimeCrystalKills = pInt(props, "allTimeCrystalKills", "0");
            allTimeAnchorKills = pInt(props, "allTimeAnchorKills", "0");
            allTimeClicks = pInt(props, "allTimeClicks", "0");
            allTimeHits = pInt(props, "allTimeHits", "0");
            allTimeDamage = pDouble(props, "allTimeDamage", "0.0");
            allTimeBlocksBroken = pInt(props, "allTimeBlocksBroken", "0");
            allTimeBlocksPlaced = pInt(props, "allTimeBlocksPlaced", "0");
            allTimeCrystalsPlaced = pInt(props, "allTimeCrystalsPlaced", "0");
            allTimeCrystalsBroken = pInt(props, "allTimeCrystalsBroken", "0");
            allTimeAnchorsPlaced = pInt(props, "allTimeAnchorsPlaced", "0");
            allTimeAnchorsBlown = pInt(props, "allTimeAnchorsBlown", "0");
            allTimeAnchorsCharged = pInt(props, "allTimeAnchorsCharged", "0");
            allTimePlayTimeTicks = pLong(props, "allTimePlayTimeTicks", "0");
            if (!com.voidcyan.client.util.StatsSeal.ok(sealedStatsText(props), props.getProperty("statsSeal"))) {
               // Edited by hand outside the game: start the all-time stats over
               System.err.println("[VoidCyan] All-time stats were edited in the config; they were reset.");
               allTimeKills = 0;
               allTimeDeaths = 0;
               allTimeCrystalDeaths = 0;
               allTimePops = 0;
               allTimeCrystalKills = 0;
               allTimeAnchorKills = 0;
               allTimeClicks = 0;
               allTimeHits = 0;
               allTimeDamage = 0.0;
               allTimeBlocksBroken = 0;
               allTimeBlocksPlaced = 0;
               allTimeCrystalsPlaced = 0;
               allTimeCrystalsBroken = 0;
               allTimeAnchorsPlaced = 0;
               allTimeAnchorsBlown = 0;
               allTimeAnchorsCharged = 0;
               allTimePlayTimeTicks = 0L;
               showNotification("Stats were edited in the config, so they were reset");
            }
            sessionBlocksBroken = pInt(props, "sessionBlocksBroken", "0");
            sessionBlocksPlaced = pInt(props, "sessionBlocksPlaced", "0");
            sessionCrystalsPlaced = pInt(props, "sessionCrystalsPlaced", "0");
            sessionCrystalsBroken = pInt(props, "sessionCrystalsBroken", "0");
            sessionAnchorsPlaced = pInt(props, "sessionAnchorsPlaced", "0");
            sessionAnchorsBlown = pInt(props, "sessionAnchorsBlown", "0");
            sessionAnchorsCharged = pInt(props, "sessionAnchorsCharged", "0");
            disableHotbarLooping = Boolean.parseBoolean(props.getProperty("disableHotbarLooping", "false"));
            isCustomHitboxEnabled = Boolean.parseBoolean(props.getProperty("isCustomHitboxEnabled", "false"));
            isCustomHitboxDynamic = Boolean.parseBoolean(props.getProperty("isCustomHitboxDynamic", "false"));
            hitboxRed = pInt(props, "hitboxRed", "255");
            hitboxGreen = pInt(props, "hitboxGreen", "0");
            hitboxBlue = pInt(props, "hitboxBlue", "0");
            hitboxThickness = pFloat(props, "hitboxThickness", "2.0");
            hitboxShowCrystal = Boolean.parseBoolean(props.getProperty("hitboxShowCrystal", "true"));
            crystalHitboxRed = pInt(props, "crystalHitboxRed", "0");
            crystalHitboxGreen = pInt(props, "crystalHitboxGreen", "200");
            crystalHitboxBlue = pInt(props, "crystalHitboxBlue", "255");
            isDamageHeartsEnabled = Boolean.parseBoolean(props.getProperty("isDamageHeartsEnabled", "false"));
            isHealthIndicatorsEnabled = Boolean.parseBoolean(props.getProperty("isHealthIndicatorsEnabled", "false"));
            healthIndicatorsMode = pInt(props, "healthIndicatorsMode", "0");
            healthIndicatorsType = pInt(props, "healthIndicatorsType", "0");
            healthIndicatorsFuseAbsorption = Boolean.parseBoolean(props.getProperty("healthIndicatorsFuseAbsorption", "true"));
            healthIndicatorsRange = pInt(props, "healthIndicatorsRange", "20");
            targetIndicatorMaxReach = pFloat(props, "targetIndicatorMaxReach", "64.0");
            targetIndicatorSpinning = Boolean.parseBoolean(props.getProperty("targetIndicatorSpinning", "true"));
            targetIndicatorSpinSpeed = pFloat(props, "targetIndicatorSpinSpeed", "1.0");
            targetIndicatorHitReachOnly = Boolean.parseBoolean(props.getProperty("targetIndicatorHitReachOnly", "false"));
            attackIndicatorEnabled = Boolean.parseBoolean(props.getProperty("attackIndicatorEnabled", "false"));
            attackIndicatorOnlyPlayers = Boolean.parseBoolean(props.getProperty("attackIndicatorOnlyPlayers", "true"));
            attackIndicatorAllowNonLiving = Boolean.parseBoolean(props.getProperty("attackIndicatorAllowNonLiving", "false"));
            antiBot = Boolean.parseBoolean(props.getProperty("antiBot", "true"));
            attackIndicatorAlwaysActive = Boolean.parseBoolean(props.getProperty("attackIndicatorAlwaysActive", "true"));
            attackIndicatorGlow = Boolean.parseBoolean(props.getProperty("attackIndicatorGlow", "true"));
            attackIndicatorHitFlash = Boolean.parseBoolean(props.getProperty("attackIndicatorHitFlash", "true"));
            attackIndicatorSmooth = Boolean.parseBoolean(props.getProperty("attackIndicatorSmooth", "true"));
            attackIndicatorStyle = props.getProperty("attackIndicatorStyle", "LEGACY");
            if ("AURA".equalsIgnoreCase(attackIndicatorStyle)) attackIndicatorStyle = "CLASSIC";
            attackIndicatorLiveTime = pFloat(props, "attackIndicatorLiveTime", "3.0");
            attackIndicatorLegacyTexture = props.getProperty("attackIndicatorLegacyTexture", "LEGACY");
            attackIndicatorLegacyRollSpeed = pInt(props, "attackIndicatorLegacyRollSpeed", "70");
            attackIndicatorLegacyScale = pInt(props, "attackIndicatorLegacyScale", "60");
            attackIndicatorTopkaRadius = pFloat(props, "attackIndicatorTopkaRadius", "50.0");
            attackIndicatorTopkaSpeed = pFloat(props, "attackIndicatorTopkaSpeed", "30.0");
            targetIndicatorLineThickness = pFloat(props, "targetIndicatorLineThickness", "2.0");
            targetIndicatorLineLength = pFloat(props, "targetIndicatorLineLength", "1.0");
            targetIndicatorOpacity = pFloat(props, "targetIndicatorOpacity", "0.8");
            targetIndicatorColorMode = props.getProperty("targetIndicatorColorMode", "RAINBOW");
            targetIndicatorColor1 = pInt(props, "targetIndicatorColor1", String.valueOf(0xFF00F5FF));
            targetIndicatorColor2 = pInt(props, "targetIndicatorColor2", String.valueOf(0xFF9B51E0));
            targetIndicatorOrbType = props.getProperty("targetIndicatorOrbType", "ORBS");
            amethystFloatCount = Math.max(1, Math.min(20, pInt(props, "amethystFloatCount", "5")));
            amethystFloating = Boolean.parseBoolean(props.getProperty("amethystFloating", "true"));
            orbCount = Math.max(1, Math.min(20, pInt(props, "orbCount", "3")));
            orbFloating = Boolean.parseBoolean(props.getProperty("orbFloating", "true"));
            targetIndicatorPosition = props.getProperty("targetIndicatorPosition", "MIDDLE");
            DamageHeartsModule.showPlayers = Boolean.parseBoolean(props.getProperty("damageHeartsShowPlayers", "true"));
            DamageHeartsModule.showHostile = Boolean.parseBoolean(props.getProperty("damageHeartsShowHostile", "true"));
            DamageHeartsModule.showPassive = Boolean.parseBoolean(props.getProperty("damageHeartsShowPassive", "true"));
            DamageHeartsModule.showAnimals = Boolean.parseBoolean(props.getProperty("damageHeartsShowAnimals", "true"));
            DamageHeartsModule.showBosses = Boolean.parseBoolean(props.getProperty("damageHeartsShowBosses", "true"));
            DamageHeartsModule.heartScale = pFloat(props, "damageHeartsHeartScale", "1.0");
            DamageHeartsModule.fadeTime = pFloat(props, "damageHeartsFadeTime", "2.0");
            DamageHeartsModule.lifetime = pFloat(props, "damageHeartsLifetime", "2.5");
            DamageHeartsModule.rainbowMode = Boolean.parseBoolean(props.getProperty("damageHeartsRainbowMode", "false"));
            DamageHeartsModule.showNumeric = Boolean.parseBoolean(props.getProperty("damageHeartsShowNumeric", "false"));
            DamageHeartsModule.rotationSpeed = pFloat(props, "damageHeartsRotationSpeed", "2.0");
            DamageHeartsModule.renderDistance = pFloat(props, "damageHeartsRenderDistance", "64.0");
            DamageHeartsModule.combineDelayMs = pInt(props, "damageHeartsCombineDelayMs", "150");
            DamageHeartsModule.goldenHeartsMode = Boolean.parseBoolean(props.getProperty("damageHeartsGoldenHeartsMode", "true"));
            DamageHeartsModule.showHearts = Boolean.parseBoolean(props.getProperty("damageHeartsShowHearts", "true"));
            DamageHeartsModule.numberStyle = Math.max(0, Math.min(com.voidcyan.client.module.damagehearts.HitNumberRenderer.STYLES.length - 1, pInt(props, "damageHeartsNumberStyle", "0")));
            DamageHeartsModule.numberScale = Math.max(0.5F, Math.min(2.5F, pFloat(props, "damageHeartsNumberScale", "1.0")));
            invHudX = pInt(props, "invHudX", "10");
            invHudY = pInt(props, "invHudY", "10");
            invHudScale = pFloat(props, "invHudScale", "1.0");
            fpsCounterX = pInt(props, "fpsCounterX", "10");
            fpsCounterY = pInt(props, "fpsCounterY", "35");
            fpsCounterScale = pFloat(props, "fpsCounterScale", "1.0");
            coordinatesX = pInt(props, "coordinatesX", "10");
            coordinatesY = pInt(props, "coordinatesY", "60");
            coordinatesScale = pFloat(props, "coordinatesScale", "1.0");
            cpsX = pInt(props, "cpsX", "10");
            cpsY = pInt(props, "cpsY", "110");
            cpsScale = pFloat(props, "cpsScale", "1.0");
            keystrokesX = pInt(props, "keystrokesX", "10");
            keystrokesY = pInt(props, "keystrokesY", "135");
            keystrokesScale = pFloat(props, "keystrokesScale", "1.0");
            keystrokesMode = pInt(props, "keystrokesMode", "4");
            keystrokesShowMouse = Boolean.parseBoolean(props.getProperty("keystrokesShowMouse", "true"));
            nickHiderTargetName = props.getProperty("nickHiderTargetName", "");
            nickHiderReplacementName = props.getProperty("nickHiderReplacementName", "Hidden");
            nickHiderUseCustomColor = Boolean.parseBoolean(props.getProperty("nickHiderUseCustomColor", "false"));

            try {
               nickHiderColor = pInt(props, "nickHiderColor", "16733695");
            } catch (Exception var7) {
            }

            invHudBorderThickness = pInt(props, "invHudBorderThickness", "2");
            invHudShowHotbar = Boolean.parseBoolean(props.getProperty("invHudShowHotbar", "false"));
            invHudShowBorders = Boolean.parseBoolean(props.getProperty("invHudShowBorders", "false"));
            invHudGlow = Boolean.parseBoolean(props.getProperty("invHudGlow", "false"));
            invHudTransparent = Boolean.parseBoolean(props.getProperty("invHudTransparent", "false"));
            invHudShowItemCount = Boolean.parseBoolean(props.getProperty("invHudShowItemCount", "true"));
            compassX = pInt(props, "compassX", "10");
            compassY = pInt(props, "compassY", "165");
            compassScale = pFloat(props, "compassScale", "1.0");
            armorStatusX = pInt(props, "armorStatusX", "10");
            armorStatusY = pInt(props, "armorStatusY", "195");
            armorStatusScale = pFloat(props, "armorStatusScale", "1.0");
            isTargetHudEnabled = Boolean.parseBoolean(props.getProperty("isTargetHudEnabled", "false"));
            targetHudX = pInt(props, "targetHudX", "150");
            targetHudY = pInt(props, "targetHudY", "150");
            targetHudScale = pFloat(props, "targetHudScale", "1.0");
            targetHudMmoArmorDisplay = Boolean.parseBoolean(props.getProperty("targetHudMmoArmorDisplay", "false"));
            targetHudMmoArmorX = pInt(props, "targetHudMmoArmorX", "150");
            targetHudMmoArmorY = pInt(props, "targetHudMmoArmorY", "215");
            targetHudMmoArmorScale = pFloat(props, "targetHudMmoArmorScale", "1.0");
            isStatsHudEnabled = Boolean.parseBoolean(props.getProperty("isStatsHudEnabled", "false"));
            statsHudX = pInt(props, "statsHudX", "10");
            statsHudY = pInt(props, "statsHudY", "100");
            statsHudScale = pFloat(props, "statsHudScale", "1.0");
            statsHudShowKills = Boolean.parseBoolean(props.getProperty("statsHudShowKills", "true"));
            statsHudShowDeaths = Boolean.parseBoolean(props.getProperty("statsHudShowDeaths", "true"));
            statsHudShowKD = Boolean.parseBoolean(props.getProperty("statsHudShowKD", "false"));
            statsHudShowPops = Boolean.parseBoolean(props.getProperty("statsHudShowPops", "true"));
            statsHudShowClicks = Boolean.parseBoolean(props.getProperty("statsHudShowClicks", "false"));
            statsHudShowHits = Boolean.parseBoolean(props.getProperty("statsHudShowHits", "false"));
            statsHudShowAttributeSwap = Boolean.parseBoolean(props.getProperty("statsHudShowAttributeSwap", "false"));
            statsHudShowAccuracy = Boolean.parseBoolean(props.getProperty("statsHudShowAccuracy", "true"));
            statsHudShowDamage = Boolean.parseBoolean(props.getProperty("statsHudShowDamage", "false"));
            statsHudShowBlocksBroken = Boolean.parseBoolean(props.getProperty("statsHudShowBlocksBroken", "false"));
            statsHudShowBlocksPlaced = Boolean.parseBoolean(props.getProperty("statsHudShowBlocksPlaced", "false"));
            statsHudShowCrystalsPlaced = Boolean.parseBoolean(props.getProperty("statsHudShowCrystalsPlaced", "false"));
            statsHudShowCrystalsBroken = Boolean.parseBoolean(props.getProperty("statsHudShowCrystalsBroken", "false"));
            statsHudShowAnchorsPlaced = Boolean.parseBoolean(props.getProperty("statsHudShowAnchorsPlaced", "false"));
            statsHudShowAnchorsBlown = Boolean.parseBoolean(props.getProperty("statsHudShowAnchorsBlown", "false"));
            statsHudShowAnchorsCharged = Boolean.parseBoolean(props.getProperty("statsHudShowAnchorsCharged", "false"));
            statsHudShowCrystalKills = Boolean.parseBoolean(props.getProperty("statsHudShowCrystalKills", "false"));
            statsHudShowCrystalDeaths = Boolean.parseBoolean(props.getProperty("statsHudShowCrystalDeaths", "false"));
            statsHudShowAnchors = Boolean.parseBoolean(props.getProperty("statsHudShowAnchors", "true"));
            statsHudShowTime = Boolean.parseBoolean(props.getProperty("statsHudShowTime", "true"));
            statsHudStatMode = pInt(props, "statsHudStatMode", "0");
            statsHudShowInMultiplayer = Boolean.parseBoolean(props.getProperty("statsHudShowInMultiplayer", "true"));
            if (targetHudScale > 5.0F) {
               targetHudScale = 1.0F;
            }

            targetHudShowArmor = Boolean.parseBoolean(props.getProperty("targetHudShowArmor", "true"));
            targetHudShowArmorDurability = Boolean.parseBoolean(props.getProperty("targetHudShowArmorDurability", "true"));
            targetHudShowEnemyCrucials = Boolean.parseBoolean(props.getProperty("targetHudShowEnemyCrucials", "true"));
            targetHudShowEnemyPearls = Boolean.parseBoolean(props.getProperty("targetHudShowEnemyPearls", "true"));
            targetHudShowEnemyGapples = Boolean.parseBoolean(props.getProperty("targetHudShowEnemyGapples", "true"));
            targetHudShowEnemyCobwebs = Boolean.parseBoolean(props.getProperty("targetHudShowEnemyCobwebs", "true"));
            targetHudShowEnemyTotems = Boolean.parseBoolean(props.getProperty("targetHudShowEnemyTotems", "true"));
            targetHudShowEnemyPops = Boolean.parseBoolean(props.getProperty("targetHudShowEnemyPops", "true"));
            targetHudShowEnemyWindCharges = Boolean.parseBoolean(props.getProperty("targetHudShowEnemyWindCharges", "false"));
            targetHudShowEnemyWindChargesUsed = Boolean.parseBoolean(props.getProperty("targetHudShowEnemyWindChargesUsed", "false"));
            targetHudShowEnemyHealthPots = Boolean.parseBoolean(props.getProperty("targetHudShowEnemyHealthPots", "false"));
            targetHudStickyEnabled = Boolean.parseBoolean(props.getProperty("targetHudStickyEnabled", "true"));
            targetHudStickyDuration = pInt(props, "targetHudStickyDuration", "3");
            targetHudAboveHead = Boolean.parseBoolean(props.getProperty("targetHudAboveHead", "false"));
            targetHudAboveHeadScale = pFloat(props, "targetHudAboveHeadScale", "1.0");
            enemyCrucialsHudX = pInt(props, "enemyCrucialsHudX", "320");
            enemyCrucialsHudY = pInt(props, "enemyCrucialsHudY", "150");
            enemyCrucialsHudScale = pFloat(props, "enemyCrucialsHudScale", "1.0");
            armorStatusDisplayMode = pInt(props, "armorStatusDisplayMode", "0");
            armorStatusShowDurabilityBar = Boolean.parseBoolean(props.getProperty("armorStatusShowDurabilityBar", "true"));
            armorStatusDurabilityBarColor = pInt(props, "armorStatusDurabilityBarColor", "65280");
            armorStatusShowEmptySlots = Boolean.parseBoolean(props.getProperty("armorStatusShowEmptySlots", "false"));
            armorStatusVanillaSlots = Boolean.parseBoolean(props.getProperty("armorStatusVanillaSlots", "true"));
            armorStatusOrientation = pInt(props, "armorStatusOrientation", "0");
            isPotionStatusEnabled = Boolean.parseBoolean(props.getProperty("isPotionStatusEnabled", "false"));
            potionStatusX = pInt(props, "potionStatusX", "10");
            potionStatusY = pInt(props, "potionStatusY", "225");
            potionStatusScale = pFloat(props, "potionStatusScale", "1.0");
            potionStatusOrientation = pInt(props, "potionStatusOrientation", "0");
            potionStatusShowDuration = Boolean.parseBoolean(props.getProperty("potionStatusShowDuration", "true"));
            potionStatusShowAmplifier = Boolean.parseBoolean(props.getProperty("potionStatusShowAmplifier", "true"));
            potionStatusStyle = pInt(props, "potionStatusStyle", "0");
            armorStatusWarningThreshold = pInt(props, "armorStatusWarningThreshold", "20");
            armorStatusWarningSound = Boolean.parseBoolean(props.getProperty("armorStatusWarningSound", "true"));
            armorStatusTransparentBg = Boolean.parseBoolean(props.getProperty("armorStatusTransparentBg", "false"));
            // Its own Transparent Background setting is now the one in Background & Border
            if (armorStatusTransparentBg) {
               com.voidcyan.client.module.HudBox.style("Armor Status").transparent = true;
               armorStatusTransparentBg = false;
            }
            armorStatusGlow = Boolean.parseBoolean(props.getProperty("armorStatusGlow", "false"));
            armorStatusWarningSoundFile = props.getProperty("armorStatusWarningSoundFile", "Default Beep");
            lowHealthAlarmSoundFile = props.getProperty("lowHealthAlarmSoundFile", "Default Beep");
            isKeyboardSoundsEnabled = Boolean.parseBoolean(props.getProperty("isKeyboardSoundsEnabled", "false"));
            playerModelOthers = Boolean.parseBoolean(props.getProperty("playerModelOthers", "true"));
            playerModelHideArmor = Boolean.parseBoolean(props.getProperty("playerModelHideArmor", "false"));
            playerModelHideHeld = Boolean.parseBoolean(props.getProperty("playerModelHideHeld", "true"));
            isScoreboardEnabled = Boolean.parseBoolean(props.getProperty("isScoreboardEnabled", "false"));
            scoreboardOffsetX = pInt(props, "scoreboardOffsetX", "0");
            scoreboardOffsetY = pInt(props, "scoreboardOffsetY", "0");
            scoreboardColor = pInt(props, "scoreboardColor", "-1");
            scoreboardScale = Math.max(0.3F, Math.min(3.0F, pFloat(props, "scoreboardScale", "1.0")));
            tabListScale = Math.max(0.3F, Math.min(1.5F, pFloat(props, "tabListScale", "1.0")));
            keyboardSoundsFile = props.getProperty("keyboardSoundsFile", "Default Beep");
            keyboardSoundsEveryKey = Boolean.parseBoolean(props.getProperty("keyboardSoundsEveryKey", "true"));
            keyboardSoundsVolume = Math.max(0, Math.min(100, pInt(props, "keyboardSoundsVolume", "70")));
            potWarnSoundFile = props.getProperty("potWarnSoundFile", "Default Beep");
            zoomSmoothAnimation = Boolean.parseBoolean(props.getProperty("zoomSmoothAnimation", "true"));
            zoomAnimationSpeed = pFloat(props, "zoomAnimationSpeed", "0.15");
            FeatureModules.load(props);
            com.voidcyan.client.more.MoreModules.load(props);
            editGuiKey = pInt(props, "editGuiKey", "93");
            isBigHeadEnabled = Boolean.parseBoolean(props.getProperty("isBigHeadEnabled", "false"));
            bigHeadSelf = Boolean.parseBoolean(props.getProperty("bigHeadSelf", "true"));
            bigHeadFriends = Boolean.parseBoolean(props.getProperty("bigHeadFriends", "true"));
            bigHeadOthers = Boolean.parseBoolean(props.getProperty("bigHeadOthers", "false"));
            bigHeadScale = pFloat(props, "bigHeadScale", "1.5");
            isChinaHatEnabled = Boolean.parseBoolean(props.getProperty("isChinaHatEnabled", "false"));
            chinaHatRed = pInt(props, "chinaHatRed", "0");
            chinaHatGreen = pInt(props, "chinaHatGreen", "0");
            chinaHatBlue = pInt(props, "chinaHatBlue", "0");
            chinaHatFilled = Boolean.parseBoolean(props.getProperty("chinaHatFilled", "false"));
            chinaHatSize = pFloat(props, "chinaHatSize", "1.0");
            chinaHatStyle = Math.max(0, Math.min(ChinaHatRenderer.STYLES.length - 1, pInt(props, "chinaHatStyle", "1")));
            chinaHatThemeColor = Boolean.parseBoolean(props.getProperty("chinaHatThemeColor", "true"));
            chinaHatColor2 = pInt(props, "chinaHatColor2", String.valueOf(0xFFFFFF));
            chinaHatTransparency = pInt(props, "chinaHatTransparency", "0");
            chinaHatHeight = pFloat(props, "chinaHatHeight", "1.0");
            chinaHatSpin = pInt(props, "chinaHatSpin", "0");
            chinaHatRim = Boolean.parseBoolean(props.getProperty("chinaHatRim", "true"));
            chinaHatFullBright = Boolean.parseBoolean(props.getProperty("chinaHatFullBright", "false"));
            chinaHatShowOn = Math.max(0, Math.min(2, pInt(props, "chinaHatShowOn", "0")));
            is3dUiEnabled = Boolean.parseBoolean(props.getProperty("is3dUiEnabled", "false"));
            threeDUiAngle = Math.max(-45, Math.min(45, pInt(props, "threeDUiAngle", "-20")));
            threeDUiDepth = Math.max(80, Math.min(400, pInt(props, "threeDUiDepth", "160")));
            threeDUiFollowMouse = Boolean.parseBoolean(props.getProperty("threeDUiFollowMouse", "true"));
            threeDUiAnimate = Boolean.parseBoolean(props.getProperty("threeDUiAnimate", "true"));
            threeDUiStyle = Math.max(0, Math.min(1, pInt(props, "threeDUiStyle", "0")));
            threeDUiThirdPerson = Boolean.parseBoolean(props.getProperty("threeDUiThirdPerson", "true"));
            threeDUiFacing = Boolean.parseBoolean(props.getProperty("threeDUiFacing", "true"));
            isPlayerEffectEnabled = Boolean.parseBoolean(props.getProperty("isPlayerEffectEnabled", "false"));
            com.voidcyan.client.module.HudAnim.load(props);
            playerEffectRed = pInt(props, "playerEffectRed", "0");
            playerEffectGreen = pInt(props, "playerEffectGreen", "245");
            playerEffectBlue = pInt(props, "playerEffectBlue", "255");
            playerEffectSize = pFloat(props, "playerEffectSize", "2.2");
            playerEffectSpin = pFloat(props, "playerEffectSpin", "1.0");
            playerEffectOpacity = pFloat(props, "playerEffectOpacity", "0.9");
            playerEffectOthers = Boolean.parseBoolean(props.getProperty("playerEffectOthers", "false"));
            playerEffectStyle = pInt(props, "playerEffectStyle", "0");
            playerEffectUseTheme = Boolean.parseBoolean(props.getProperty("playerEffectUseTheme", "true"));
            playerEffectGround = Boolean.parseBoolean(props.getProperty("playerEffectGround", "true"));
            jumpEffectEnabled = Boolean.parseBoolean(props.getProperty("jumpEffectEnabled", "true"));
            jumpEffectStyle = pInt(props, "jumpEffectStyle", "0");
            com.voidcyan.client.cosmetic.Cosmetics.load(props);
            com.voidcyan.client.module.IslandHud.load(props);
            com.voidcyan.client.module.FlowerField.load(props);
            com.voidcyan.client.module.CustomSky.load(props);
            com.voidcyan.client.module.Drugs.load(props);
            com.voidcyan.client.util.ClickSounds.load(props);
            com.voidcyan.client.cosmetic.CosmeticSync.load(props);
            com.voidcyan.client.module.Minimap.load(props);
            com.voidcyan.client.module.NowPlaying.load(props);
            com.voidcyan.client.module.PlayerShaderFill.load(props);
            com.voidcyan.client.module.WorldMap.load(props);
            com.voidcyan.client.chess.ChessNet.acceptInvites = Boolean.parseBoolean(props.getProperty("chessInvites", "true"));
            com.voidcyan.client.chess.ChessNet.friendsOnly = Boolean.parseBoolean(props.getProperty("chessFriendsOnly", "false"));
            com.voidcyan.client.chess.ChessArchive.autoSave = Boolean.parseBoolean(props.getProperty("chessAutoSave", "true"));
            com.voidcyan.client.screen.BeeDashScreen.best = (int)pLong(props, "beeDashBest", "0");
            com.voidcyan.client.screen.SettingsStyle.load(props);
            com.voidcyan.client.screen.CardsLook.load(props);
            com.voidcyan.client.screen.StandardLook.load(props);
            com.voidcyan.client.screen.OrbitLook.load(props);
            com.voidcyan.client.screen.GuiLook.load(props);
            com.voidcyan.client.screen.PerGuiStyles.load(props);
            com.voidcyan.client.module.VisualTweaks.load(props);
            com.voidcyan.client.screen.BaseSettingsScreen.loadFolded(props.getProperty("foldedSections", ""));
            com.voidcyan.client.util.ClientFonts.load(props);
            com.voidcyan.client.screen.GuiParts.load(props);
            com.voidcyan.client.module.KillEffects.load(props);
            jumpEffectUseTheme = Boolean.parseBoolean(props.getProperty("jumpEffectUseTheme", "true"));
            jumpEffectRed = pInt(props, "jumpEffectRed", "0");
            jumpEffectGreen = pInt(props, "jumpEffectGreen", "245");
            jumpEffectBlue = pInt(props, "jumpEffectBlue", "255");
            jumpEffectSize = pFloat(props, "jumpEffectSize", "4.0");
            jumpEffectDuration = pFloat(props, "jumpEffectDuration", "1.0");
            hitParticlesEnabled = Boolean.parseBoolean(props.getProperty("hitParticlesEnabled", "true"));
            hitParticleStyle = pInt(props, "hitParticleStyle", "0");
            hitParticleCount = pInt(props, "hitParticleCount", "8");
            hitParticleSize = pFloat(props, "hitParticleSize", "1.0");
            hitParticleShardColor = pInt(props, "hitParticleShardColor", "11553750") & 0xFFFFFF;
            isInvHighlightEnabled = Boolean.parseBoolean(props.getProperty("isInvHighlightEnabled", "false"));
            invHighlightItems = props.getProperty("invHighlightItems", "minecraft:totem_of_undying");
            invHighlightRed = pInt(props, "invHighlightRed", "255");
            invHighlightGreen = pInt(props, "invHighlightGreen", "0");
            invHighlightBlue = pInt(props, "invHighlightBlue", "0");
            isMouseStrokesEnabled = Boolean.parseBoolean(props.getProperty("isMouseStrokesEnabled", "false"));
            mouseStrokesX = pInt(props, "mouseStrokesX", "100");
            mouseStrokesY = pInt(props, "mouseStrokesY", "100");
            mouseStrokesScale = pFloat(props, "mouseStrokesScale", "1.0");
            mouseStrokesShowCross = Boolean.parseBoolean(props.getProperty("mouseStrokesShowCross", "true"));
            mouseStrokesSensitivity = pFloat(props, "mouseStrokesSensitivity", "2.0");
            mouseStrokesSymbolRed = pInt(props, "mouseStrokesSymbolRed", "0");
            mouseStrokesSymbolGreen = pInt(props, "mouseStrokesSymbolGreen", "150");
            mouseStrokesSymbolBlue = pInt(props, "mouseStrokesSymbolBlue", "255");
            mouseStrokesBoxRed = pInt(props, "mouseStrokesBoxRed", "255");
            isTransparentShieldEnabled = Boolean.parseBoolean(props.getProperty("isTransparentShieldEnabled", "false"));
            transparentShieldOpacity = pInt(props, "transparentShieldOpacity", "40");
            isLogoutSpotsEnabled = Boolean.parseBoolean(props.getProperty("isLogoutSpotsEnabled", "false"));
            logoutSpotsDetectDisappears = Boolean.parseBoolean(props.getProperty("logoutSpotsDetectDisappears", "true"));
            logoutSpotsLeaveMessages = Boolean.parseBoolean(props.getProperty("logoutSpotsLeaveMessages", "true"));
            logoutSpotsIgnoreFriends = Boolean.parseBoolean(props.getProperty("logoutSpotsIgnoreFriends", "true"));
            logoutSpotsCreateWaypoints = Boolean.parseBoolean(props.getProperty("logoutSpotsCreateWaypoints", "false"));
            logoutSpotsSaveRotation = Boolean.parseBoolean(props.getProperty("logoutSpotsSaveRotation", "true"));
            logoutSpotsSaveHeldItem = Boolean.parseBoolean(props.getProperty("logoutSpotsSaveHeldItem", "true"));
            logoutSpotsSound = Boolean.parseBoolean(props.getProperty("logoutSpotsSound", "true"));
            logoutSpotsRemoveOnRejoin = Boolean.parseBoolean(props.getProperty("logoutSpotsRemoveOnRejoin", "true"));
            logoutSpotsThroughWalls = Boolean.parseBoolean(props.getProperty("logoutSpotsThroughWalls", "true"));
            logoutSpotsExpireMinutes = Math.max(0, Math.min(1440, pInt(props, "logoutSpotsExpireMinutes", "60")));
            primaryColorR = pInt(props, "primaryColorR", "0");
            primaryColorG = pInt(props, "primaryColorG", "255");
            primaryColorB = pInt(props, "primaryColorB", "255");
            secondaryColorR = pInt(props, "secondaryColorR", "255");
            secondaryColorG = pInt(props, "secondaryColorG", "0");
            secondaryColorB = pInt(props, "secondaryColorB", "255");
            rgbChromaEnabled = Boolean.parseBoolean(props.getProperty("rgbChromaEnabled", "false"));
            colorTheme = props.getProperty("colorTheme", "Cyan");
            rgbSpeed = pInt(props, "rgbSpeed", "5");
            hudFpsLimit = pInt(props, "hudFpsLimit", "0");
            CustomF3Manager.load(props);
            DeathInfoManager.load(props);
         } catch (Exception e) {
            System.err.println("[VoidCyan] Could not fully load config, using defaults for the rest: " + e);
         }
      }
   }

   private static int pInt(Properties p, String key, String def) {
      try { return Integer.parseInt(p.getProperty(key, def).trim()); } catch (Exception e) { return Integer.parseInt(def); }
   }

   private static float pFloat(Properties p, String key, String def) {
      try { return Float.parseFloat(p.getProperty(key, def).trim()); } catch (Exception e) { return Float.parseFloat(def); }
   }

   private static double pDouble(Properties p, String key, String def) {
      try { return Double.parseDouble(p.getProperty(key, def).trim()); } catch (Exception e) { return Double.parseDouble(def); }
   }

   private static long pLong(Properties p, String key, String def) {
      try { return Long.parseLong(p.getProperty(key, def).trim()); } catch (Exception e) { return Long.parseLong(def); }
   }

   public static void syncDamageHeartsToModule() {
      DamageHeartsModule.isEnabled = isDamageHeartsEnabled;
   }

   public static void markConfigDirty() {
      configDirty = true;
   }

   public static void saveConfig() {
      configDirty = false;
      Properties props = new Properties();
      props.setProperty("invHudEnabled", String.valueOf(isInvHudEnabled));
      props.setProperty("editGuiBgEnabled", String.valueOf(editGuiBgEnabled));
      props.setProperty("clickGuiBgEnabled", String.valueOf(clickGuiBgEnabled));
      props.setProperty("guiBgOpacity", String.valueOf(guiBgOpacity));
      props.setProperty("guiBackgroundImagePath", guiBackgroundImagePath);
      props.setProperty("optimizeItems", String.valueOf(OptimizeManager.optimizeItems));
      props.setProperty("optimizeChests", String.valueOf(OptimizeManager.optimizeChests));
      props.setProperty("optimizeSigns", String.valueOf(OptimizeManager.optimizeSigns));
      props.setProperty("optimizePlayers", String.valueOf(OptimizeManager.optimizePlayers));
      props.setProperty("optimizeGlassBlocksView", String.valueOf(OptimizeManager.glassBlocksView));
      props.setProperty("optimizeCullHiddenMobs", String.valueOf(OptimizeManager.cullHiddenMobs));
      props.setProperty("optimizeEntityDistance", String.valueOf(OptimizeManager.entityDistance));
      props.setProperty("optimizeBlockEntityDistance", String.valueOf(OptimizeManager.blockEntityDistance));
      props.setProperty("optimizeHideBlockParticles", String.valueOf(OptimizeManager.hideBlockParticles));
      props.setProperty("optimizeHideExplosionParticles", String.valueOf(OptimizeManager.hideExplosionParticles));
      props.setProperty("optimizeHideWeather", String.valueOf(OptimizeManager.hideWeather));
      props.setProperty("optimizeUnfocusedFps", String.valueOf(OptimizeManager.unfocusedFps));
      props.setProperty("optimizeAfkFps", String.valueOf(OptimizeManager.afkFps));
      props.setProperty("optimizeParticleCap", String.valueOf(OptimizeManager.particleCapPerTick));
      props.setProperty("optimizeParticleDistance", String.valueOf(OptimizeManager.particleDistance));
      props.setProperty("optimizeNameTagDistance", String.valueOf(OptimizeManager.nameTagDistance));
      props.setProperty("optimizeHideClouds", String.valueOf(OptimizeManager.hideClouds));
      props.setProperty("optimizeFreezeTextures", String.valueOf(OptimizeManager.freezeTextureAnimations));
      props.setProperty("optimizeCleanOnLeave", String.valueOf(OptimizeManager.cleanOnLeave));
      props.setProperty("optimizeRenderDistanceCap", String.valueOf(OptimizeManager.renderDistanceCap));
      props.setProperty("optimizeCullHiddenEntities", String.valueOf(OptimizeManager.cullHiddenEntities));
      props.setProperty("optimizeCullHiddenBlockEntities", String.valueOf(OptimizeManager.cullHiddenBlockEntities));
      props.setProperty("optimizeAdaptiveTargetFps", String.valueOf(OptimizeManager.adaptiveTargetFps));
      props.setProperty("optimizeVideoBackup", com.voidcyan.client.OptimizeVideo.backup);
      props.setProperty("hudRenderFpsLimit", String.valueOf(OptimizeManager.hudFpsLimit));
      props.setProperty("optimizeSignTextDistance", String.valueOf(OptimizeManager.signTextDistance));
      props.setProperty("optimizeSoundSpam", String.valueOf(OptimizeManager.optimizeSoundSpam));
      props.setProperty("optimizePistons", String.valueOf(OptimizeManager.optimizePistons));
      props.setProperty("optimizeChestLids", String.valueOf(OptimizeManager.optimizeChestLids));
      props.setProperty("optimizeTnt", String.valueOf(OptimizeManager.optimizeTnt));
      props.setProperty("optimizeXpOrbs", String.valueOf(OptimizeManager.optimizeXpOrbs));
      props.setProperty("optimizeFallingBlocks", String.valueOf(OptimizeManager.optimizeFallingBlocks));
      props.setProperty("optimizeFireworks", String.valueOf(OptimizeManager.optimizeFireworks));
      props.setProperty("optimizeItemFrames", String.valueOf(OptimizeManager.optimizeItemFrames));
      props.setProperty("optimizeShadows", String.valueOf(OptimizeManager.optimizeShadows));
      props.setProperty("optimizePersistentChunks", String.valueOf(OptimizeManager.optimizePersistentChunks));
      props.setProperty("critEffects", String.valueOf(CritEffectsManager.enabled));
      props.setProperty("fpsCounterEnabled", String.valueOf(isFpsCounterEnabled));
      props.setProperty("coordinatesEnabled", String.valueOf(isCoordinatesEnabled));
      props.setProperty("cpsEnabled", String.valueOf(isCpsEnabled));
      props.setProperty("keystrokesEnabled", String.valueOf(isKeystrokesEnabled));
      props.setProperty("nickHiderEnabled", String.valueOf(isNickHiderEnabled));
      props.setProperty("peerNickEnabled", String.valueOf(isPeerNickEnabled));
      props.setProperty("peerNicknames", peerNicknames);
      props.setProperty("peerNickMode", String.valueOf(peerNickMode));
      props.setProperty("peerNickEveryone", peerNickEveryone);
      props.setProperty("invHudShowBorders", String.valueOf(invHudShowBorders));
      props.setProperty("invHudGlow", String.valueOf(invHudGlow));
      props.setProperty("armorStatusGlow", String.valueOf(armorStatusGlow));
      props.setProperty("invHudX", String.valueOf(invHudX));
      props.setProperty("invHudY", String.valueOf(invHudY));
      props.setProperty("invHudScale", String.valueOf(invHudScale));
      props.setProperty("fpsCounterX", String.valueOf(fpsCounterX));
      props.setProperty("fpsCounterY", String.valueOf(fpsCounterY));
      props.setProperty("fpsCounterScale", String.valueOf(fpsCounterScale));
      props.setProperty("coordinatesX", String.valueOf(coordinatesX));
      props.setProperty("coordinatesY", String.valueOf(coordinatesY));
      props.setProperty("coordinatesScale", String.valueOf(coordinatesScale));
      props.setProperty("cpsX", String.valueOf(cpsX));
      props.setProperty("cpsY", String.valueOf(cpsY));
      props.setProperty("cpsScale", String.valueOf(cpsScale));
      props.setProperty("keystrokesX", String.valueOf(keystrokesX));
      props.setProperty("keystrokesY", String.valueOf(keystrokesY));
      props.setProperty("keystrokesScale", String.valueOf(keystrokesScale));
      props.setProperty("keystrokesMode", String.valueOf(keystrokesMode));
      props.setProperty("keystrokesShowMouse", String.valueOf(keystrokesShowMouse));
      props.setProperty("nickHiderTargetName", nickHiderTargetName);
      props.setProperty("nickHiderReplacementName", nickHiderReplacementName);
      props.setProperty("nickHiderUseCustomColor", String.valueOf(nickHiderUseCustomColor));
      props.setProperty("nickHiderColor", String.valueOf(nickHiderColor));
      props.setProperty("invHudBorderThickness", String.valueOf(invHudBorderThickness));
      props.setProperty("invHudShowHotbar", String.valueOf(invHudShowHotbar));
      props.setProperty("invHudTransparent", String.valueOf(invHudTransparent));
      props.setProperty("invHudShowItemCount", String.valueOf(invHudShowItemCount));
      props.setProperty("compassEnabled", String.valueOf(isCompassEnabled));
      props.setProperty("isTargetHudEnabled", String.valueOf(isTargetHudEnabled));
      props.setProperty("isStatsHudEnabled", String.valueOf(isStatsHudEnabled));
      props.setProperty("isFreelookEnabled", String.valueOf(isFreelookEnabled));
      props.setProperty("freelookAutoContainer", String.valueOf(freelookAutoContainer));
      props.setProperty("freelookAutoFollow", String.valueOf(freelookAutoFollow));
      props.setProperty("tiltedGuis", String.valueOf(tiltedGuis));
      props.setProperty("isZoomEnabled", String.valueOf(isZoomEnabled));
      props.setProperty("isFullbrightEnabled", String.valueOf(isFullbrightEnabled));
      props.setProperty("isBigItemsEnabled", String.valueOf(isBigItemsEnabled));
      props.setProperty("isItemPhysicsEnabled", String.valueOf(isItemPhysicsEnabled));
      props.setProperty("itemPhysicsRotationX", String.valueOf(itemPhysicsRotationX));
      props.setProperty("itemPhysicsOffsetY", String.valueOf(itemPhysicsOffsetY));
      props.setProperty("itemPhysicsOffsetZ", String.valueOf(itemPhysicsOffsetZ));
      props.setProperty("itemPhysicsFallFlips", String.valueOf(itemPhysicsFallFlips));
      props.setProperty("itemPhysicsFlipsPerBlock", String.valueOf(itemPhysicsFlipsPerBlock));
      props.setProperty("isPlayerModelEnabled", String.valueOf(isPlayerModelEnabled));
      props.setProperty("playerModelScale", String.valueOf(playerModelScale));
      props.setProperty("bigItemsItemIds", bigItemsItemIds != null ? bigItemsItemIds : "");
      props.setProperty("bigItemsScale", String.valueOf(bigItemsScale));
      props.setProperty("isLowHealthAlarmEnabled", String.valueOf(isLowHealthAlarmEnabled));
      props.setProperty("lowHealthAlarmSound", String.valueOf(lowHealthAlarmSound));
      props.setProperty("lowHealthAlarmText", String.valueOf(lowHealthAlarmText));
      props.setProperty("lowHealthAlarmThreshold", String.valueOf(lowHealthAlarmThreshold));
      props.setProperty("lowHealthTotemThreshold", String.valueOf(lowHealthTotemThreshold));
      props.setProperty("lowHealthAlarmX", String.valueOf(lowHealthAlarmX));
      props.setProperty("lowHealthAlarmY", String.valueOf(lowHealthAlarmY));
      props.setProperty("lowHealthAlarmScale", String.valueOf(lowHealthAlarmScale));
      props.setProperty("lowHealthUseThemeColor", String.valueOf(lowHealthUseThemeColor));
      props.setProperty("isPotWarningEnabled", String.valueOf(isPotWarningEnabled));
      props.setProperty("potWarnLowPots", String.valueOf(potWarnLowPots));
      props.setProperty("potWarnPotThreshold", String.valueOf(potWarnPotThreshold));
      props.setProperty("potWarnLowEffects", String.valueOf(potWarnLowEffects));
      props.setProperty("potWarnEffectThreshold", String.valueOf(potWarnEffectThreshold));
      props.setProperty("potWarnSound", String.valueOf(potWarnSound));
      props.setProperty("potWarnShowText", String.valueOf(potWarnShowText));
      props.setProperty("potWarnUseThemeColor", String.valueOf(potWarnUseThemeColor));
      props.setProperty("potWarnIgnoredEffects", potWarnIgnoredEffects);
      props.setProperty("potWarningX", String.valueOf(potWarningX));
      props.setProperty("potWarningY", String.valueOf(potWarningY));
      props.setProperty("potWarningScale", String.valueOf(potWarningScale));
      props.setProperty("isDropPreventionEnabled", String.valueOf(isDropPreventionEnabled));
      props.setProperty("dropPreventionItems", String.valueOf(dropPreventionItems));
      props.setProperty("isHitColorEnabled", String.valueOf(isHitColorEnabled));
      props.setProperty("isHurtTimeEnabled", String.valueOf(isHurtTimeEnabled));
      props.setProperty("isRobbedCheckEnabled", String.valueOf(isRobbedCheckEnabled));
      props.setProperty("robbedShowAdded", String.valueOf(robbedShowAdded));
      props.setProperty("isCustomHotbarEnabled", String.valueOf(isCustomHotbarEnabled));
      props.setProperty("customHotbarStyleSlots", String.valueOf(customHotbarStyleSlots));
      props.setProperty("customHotbarOpacity", String.valueOf(customHotbarOpacity));
      props.setProperty("customHotbarStyle", String.valueOf(customHotbarStyle));
      props.setProperty("customHotbarKeybinds", String.valueOf(customHotbarKeybinds));
      props.setProperty("customHotbarSmooth", String.valueOf(customHotbarSmooth));
      props.setProperty("customHotbarTotals", String.valueOf(customHotbarTotals));
      props.setProperty("customHotbarDurabilityWarn", String.valueOf(customHotbarDurabilityWarn));
      props.setProperty("customHotbarShowOffhand", String.valueOf(customHotbarShowOffhand));
      props.setProperty("customHotbarDamageTrail", String.valueOf(customHotbarDamageTrail));
      props.setProperty("customHotbarThemeBars", String.valueOf(customHotbarThemeBars));
      props.setProperty("inventoryRecipeRight", String.valueOf(inventoryRecipeRight));
      props.setProperty("isHotbarKeysEnabled", String.valueOf(isHotbarKeysEnabled));
      props.setProperty("hotbarKeysScale", String.valueOf(hotbarKeysScale));
      props.setProperty("hotbarKeysColor", String.valueOf(hotbarKeysColor));
      props.setProperty("hotbarKeysShadow", String.valueOf(hotbarKeysShadow));
      props.setProperty("chatPeekKey", String.valueOf(chatPeekKey));
      props.setProperty("chatPeekMode", String.valueOf(chatPeekMode));
      props.setProperty("chatPeekOpacity", String.valueOf(chatPeekOpacity));
      props.setProperty("isChatMessageHeadsEnabled", String.valueOf(isChatMessageHeadsEnabled));
      props.setProperty("isContainerSearchEnabled", String.valueOf(isContainerSearchEnabled));
      props.setProperty("containerSearchDarkness", String.valueOf(containerSearchDarkness));
      props.setProperty("isHealCounterEnabled", String.valueOf(isHealCounterEnabled));
      props.setProperty("healCounterPotions", String.valueOf(healCounterPotions));
      props.setProperty("healCounterSoups", String.valueOf(healCounterSoups));
      props.setProperty("healCounterHideEmpty", String.valueOf(healCounterHideEmpty));
      props.setProperty("healCounterTheme", String.valueOf(healCounterTheme));
      props.setProperty("healCounterOpacity", String.valueOf(healCounterOpacity));
      props.setProperty("healCounterX", String.valueOf(healCounterX));
      props.setProperty("healCounterY", String.valueOf(healCounterY));
      props.setProperty("healCounterScale", String.valueOf(healCounterScale));
      props.setProperty("isItemNotifEnabled", String.valueOf(isItemNotifEnabled));
      props.setProperty("itemNotifIcon", String.valueOf(itemNotifIcon));
      props.setProperty("itemNotifName", String.valueOf(itemNotifName));
      props.setProperty("itemNotifAmount", String.valueOf(itemNotifAmount));
      props.setProperty("itemNotifEnchants", String.valueOf(itemNotifEnchants));
      props.setProperty("itemNotifDurability", String.valueOf(itemNotifDurability));
      props.setProperty("itemNotifMerge", String.valueOf(itemNotifMerge));
      props.setProperty("itemNotifDuration", String.valueOf(itemNotifDuration));
      props.setProperty("itemNotifMax", String.valueOf(itemNotifMax));
      props.setProperty("itemNotifTheme", String.valueOf(itemNotifTheme));
      props.setProperty("itemNotifAnimation", String.valueOf(itemNotifAnimation));
      props.setProperty("itemNotifOpacity", String.valueOf(itemNotifOpacity));
      props.setProperty("itemNotifX", String.valueOf(itemNotifX));
      props.setProperty("itemNotifY", String.valueOf(itemNotifY));
      props.setProperty("itemNotifScale", String.valueOf(itemNotifScale));
      props.setProperty("isActionDelayEnabled", String.valueOf(isActionDelayEnabled));
      props.setProperty("actionDelayPlace", String.valueOf(actionDelayPlace));
      props.setProperty("actionDelayBreak", String.valueOf(actionDelayBreak));
      props.setProperty("actionDelayAttack", String.valueOf(actionDelayAttack));
      props.setProperty("actionDelayUse", String.valueOf(actionDelayUse));
      props.setProperty("actionDelayMode", String.valueOf(actionDelayMode));
      props.setProperty("actionDelayTheme", String.valueOf(actionDelayTheme));
      props.setProperty("actionDelayAnimation", String.valueOf(actionDelayAnimation));
      props.setProperty("actionDelayMaxHistory", String.valueOf(actionDelayMaxHistory));
      props.setProperty("actionDelayFadeDelay", String.valueOf(actionDelayFadeDelay));
      props.setProperty("actionDelayOpacity", String.valueOf(actionDelayOpacity));
      props.setProperty("actionDelayDynamicColors", String.valueOf(actionDelayDynamicColors));
      props.setProperty("actionDelayIcons", String.valueOf(actionDelayIcons));
      props.setProperty("actionDelayLabels", String.valueOf(actionDelayLabels));
      props.setProperty("actionDelayX", String.valueOf(actionDelayX));
      props.setProperty("actionDelayY", String.valueOf(actionDelayY));
      props.setProperty("actionDelayScale", String.valueOf(actionDelayScale));
      props.setProperty("isGroundDistEnabled", String.valueOf(isGroundDistEnabled));
      props.setProperty("groundDistOnlyInAir", String.valueOf(groundDistOnlyInAir));
      props.setProperty("groundDistLabel", String.valueOf(groundDistLabel));
      props.setProperty("groundDistColors", String.valueOf(groundDistColors));
      props.setProperty("groundDistDecimals", String.valueOf(groundDistDecimals));
      props.setProperty("groundDistTheme", String.valueOf(groundDistTheme));
      props.setProperty("groundDistOpacity", String.valueOf(groundDistOpacity));
      props.setProperty("groundDistX", String.valueOf(groundDistX));
      props.setProperty("groundDistY", String.valueOf(groundDistY));
      props.setProperty("groundDistScale", String.valueOf(groundDistScale));
      props.setProperty("hurtTimeColor", String.valueOf(hurtTimeColor));
      props.setProperty("hurtTimeAlpha", String.valueOf(hurtTimeAlpha));
      props.setProperty("hurtTimePlayers", String.valueOf(hurtTimePlayers));
      props.setProperty("hurtTimeMobs", String.valueOf(hurtTimeMobs));
      props.setProperty("hurtTimeSelf", String.valueOf(hurtTimeSelf));
      props.setProperty("hurtTimeArmor", String.valueOf(hurtTimeArmor));
      props.setProperty("isHandShaderEnabled", String.valueOf(isHandShaderEnabled));
      props.setProperty("handShaderColor", String.valueOf(handShaderColor));
      props.setProperty("handShaderAlpha", String.valueOf(handShaderAlpha));
      props.setProperty("handShaderTextured", String.valueOf(handShaderTextured));
      props.setProperty("handShaderGradient", String.valueOf(handShaderGradient));
      props.setProperty("handShaderColor2", String.valueOf(handShaderColor2));
      props.setProperty("handShaderOutline", String.valueOf(handShaderOutline));
      props.setProperty("handShaderLineWidth", String.valueOf(handShaderLineWidth));
      props.setProperty("handShaderArm", String.valueOf(handShaderArm));
      props.setProperty("handShaderItems", String.valueOf(handShaderItems));
      props.setProperty("handShaderStyle", String.valueOf(handShaderStyle));
      props.setProperty("handShaderRainbow", String.valueOf(handShaderRainbow));
      props.setProperty("isPlayerShaderEnabled", String.valueOf(isPlayerShaderEnabled));
      props.setProperty("guiAtmosphere", String.valueOf(guiAtmosphere));
      props.setProperty("guiAtmosphereEnabled", String.valueOf(guiAtmosphereEnabled));
      props.setProperty("guiCursorLight", String.valueOf(guiCursorLight));
      props.setProperty("guiParallax", String.valueOf(guiParallax));
      props.setProperty("guiCursorLightColor", String.valueOf(guiCursorLightColor));
      props.setProperty("guiEnvironment", String.valueOf(guiEnvironment));
      props.setProperty("guiAtmoOpacity", String.valueOf(guiAtmoOpacity));
      props.setProperty("guiEnvOpacity", String.valueOf(guiEnvOpacity));
      props.setProperty("guiCardOpacity", String.valueOf(guiCardOpacity));
      props.setProperty("isWorldEnvEnabled", String.valueOf(isWorldEnvEnabled));
      props.setProperty("worldEnvType", String.valueOf(worldEnvType));
      props.setProperty("worldEnvRate", String.valueOf(worldEnvRate));
      props.setProperty("worldEnvRadius", String.valueOf(worldEnvRadius));
      props.setProperty("worldEnvFogMode", String.valueOf(worldEnvFogMode));
      props.setProperty("worldEnvWind", String.valueOf(worldEnvWind));
      props.setProperty("worldEnvSize", String.valueOf(worldEnvSize));
      props.setProperty("worldEnvSounds", String.valueOf(worldEnvSounds));
      props.setProperty("worldEnvPuddles", String.valueOf(worldEnvPuddles));
      props.setProperty("worldEnvFogRadius", String.valueOf(worldEnvFogRadius));
      props.setProperty("worldEnvFogColor", String.valueOf(worldEnvFogColor));
      props.setProperty("playerShaderColor", String.valueOf(playerShaderColor));
      props.setProperty("playerShaderSelf", String.valueOf(playerShaderSelf));
      props.setProperty("playerShaderRainbow", String.valueOf(playerShaderRainbow));
      props.setProperty("playerShaderRange", String.valueOf(playerShaderRange));
      props.setProperty("hitColorApplyToSelf", String.valueOf(hitColorApplyToSelf));
      props.setProperty("hitColorApplyToArmor", String.valueOf(hitColorApplyToArmor));
      props.setProperty("hitColorApplyToArmorStands", String.valueOf(hitColorApplyToArmorStands));
      props.setProperty("hitColorRed", String.valueOf(hitColorRed));
      props.setProperty("hitColorGreen", String.valueOf(hitColorGreen));
      props.setProperty("hitColorBlue", String.valueOf(hitColorBlue));
      props.setProperty("hitColorAlpha", String.valueOf(hitColorAlpha));
      props.setProperty("hitColorDuration", String.valueOf(hitColorDuration));
      props.setProperty("customHitboxRange", String.valueOf(customHitboxRange));
      props.setProperty("isTotemPopColorEnabled", String.valueOf(isTotemPopColorEnabled));
      props.setProperty("totemPopColorDetectSelf", String.valueOf(totemPopColorDetectSelf));
      props.setProperty("totemPopColorDetectOthers", String.valueOf(totemPopColorDetectOthers));
      props.setProperty("totemPopColorApplyToArmor", String.valueOf(totemPopColorApplyToArmor));
      props.setProperty("totemPopColorApplyToArmorStands", String.valueOf(totemPopColorApplyToArmorStands));
      props.setProperty("totemPopColorRed", String.valueOf(totemPopColorRed));
      props.setProperty("totemPopColorGreen", String.valueOf(totemPopColorGreen));
      props.setProperty("totemPopColorBlue", String.valueOf(totemPopColorBlue));
      props.setProperty("totemPopColorAlpha", String.valueOf(totemPopColorAlpha));
      props.setProperty("totemPopColorDuration", String.valueOf(totemPopColorDuration));
      props.setProperty("isDamageColorEnabled", String.valueOf(isDamageColorEnabled));
      props.setProperty("damageColorApplyToSelf", String.valueOf(damageColorApplyToSelf));
      props.setProperty("damageColorApplyToPlayers", String.valueOf(damageColorApplyToPlayers));
      props.setProperty("damageColorApplyToEntities", String.valueOf(damageColorApplyToEntities));
      props.setProperty("damageColorApplyToArmor", String.valueOf(damageColorApplyToArmor));
      props.setProperty("damageColorApplyToArmorStands", String.valueOf(damageColorApplyToArmorStands));
      props.setProperty("damageColorRed", String.valueOf(damageColorRed));
      props.setProperty("damageColorGreen", String.valueOf(damageColorGreen));
      props.setProperty("damageColorBlue", String.valueOf(damageColorBlue));
      props.setProperty("damageColorAlpha", String.valueOf(damageColorAlpha));
      props.setProperty("damageColorDuration", String.valueOf(damageColorDuration));
      props.setProperty("disableHotbarLooping", String.valueOf(disableHotbarLooping));
      props.setProperty("isComboCounterEnabled", String.valueOf(isComboCounterEnabled));
      props.setProperty("comboCounterX", String.valueOf(comboCounterX));
      props.setProperty("comboCounterY", String.valueOf(comboCounterY));
      props.setProperty("comboCounterScale", String.valueOf(comboCounterScale));
      props.setProperty("comboResetKeybind", String.valueOf(comboResetKeybind));
      props.setProperty("comboTimeout", String.valueOf(comboTimeout));
      props.setProperty("comboVersion", String.valueOf(comboVersion));
      props.setProperty("isPingDisplayEnabled", String.valueOf(isPingDisplayEnabled));
      props.setProperty("pingDisplayX", String.valueOf(pingDisplayX));
      props.setProperty("pingDisplayY", String.valueOf(pingDisplayY));
      props.setProperty("pingDisplayScale", String.valueOf(pingDisplayScale));
      props.setProperty("isActionBarEnabled", String.valueOf(isActionBarEnabled));
      props.setProperty("actionBarX", String.valueOf(actionBarX));
      props.setProperty("actionBarY", String.valueOf(actionBarY));
      props.setProperty("actionBarScale", String.valueOf(actionBarScale));
      props.setProperty("isHurtcamEnabled", String.valueOf(isHurtcamEnabled));
      props.setProperty("isPumpkinEnabled", String.valueOf(isPumpkinEnabled));
      props.setProperty("isWaterFogEnabled", String.valueOf(isWaterFogEnabled));
      props.setProperty("isPortalEnabled", String.valueOf(isPortalEnabled));
      props.setProperty("isFireEnabled", String.valueOf(isFireEnabled));
      props.setProperty("isViewModelEnabled", String.valueOf(isViewModelEnabled));
      props.setProperty("vmMainHandOn", String.valueOf(isMainHandViewModelEnabled));
      props.setProperty("vmOffHandOn", String.valueOf(isOffHandViewModelEnabled));
      props.setProperty("mainHandGlobal", mainHandGlobal.serialize());
      props.setProperty("offHandGlobal", offHandGlobal.serialize());
      props.stringPropertyNames().stream().filter(k -> k.startsWith("vmMain_") || k.startsWith("vmOff_")).forEach(props::remove);

      for (Entry<String, VoidCyanClient.ViewModelSettings> e : mainHandItemOverrides.entrySet()) {
         props.setProperty("vmMain_" + e.getKey(), e.getValue().serialize());
      }

      for (Entry<String, VoidCyanClient.ViewModelSettings> e : offHandItemOverrides.entrySet()) {
         props.setProperty("vmOff_" + e.getKey(), e.getValue().serialize());
      }

      props.setProperty("isItemAnimationsEnabled", String.valueOf(isItemAnimationsEnabled));
      props.setProperty("itemAnimationMode", String.valueOf(itemAnimationMode));
      props.setProperty("itemAnimationSwingDuration", String.valueOf(itemAnimationSwingDuration));
      props.setProperty("customSwingPitch", String.valueOf(customSwingPitch));
      props.setProperty("customSwingYaw", String.valueOf(customSwingYaw));
      props.setProperty("customSwingRoll", String.valueOf(customSwingRoll));
      props.setProperty("isCustomFovEnabled", String.valueOf(isCustomFovEnabled));
      props.setProperty("customFov", String.valueOf(customFov));
      props.setProperty("isParticlesEnabled", String.valueOf(isParticlesEnabled));
      props.setProperty("isExplosionParticlesEnabled", String.valueOf(isExplosionParticlesEnabled));
      props.setProperty("isPotionParticlesEnabled", String.valueOf(isPotionParticlesEnabled));
      props.setProperty("isCriticalParticlesEnabled", String.valueOf(isCriticalParticlesEnabled));
      props.setProperty("isDamageParticlesEnabled", String.valueOf(isDamageParticlesEnabled));
      props.setProperty("isChatHeadsEnabled", String.valueOf(isChatHeadsEnabled));
      props.setProperty("isShulkerPreviewEnabled", String.valueOf(isShulkerPreviewEnabled));
      props.setProperty("shulkerPreviewKey", String.valueOf(shulkerPreviewKey));
      props.setProperty("shulkerPreviewHoldOnly", String.valueOf(shulkerPreviewNeedKey));
      props.setProperty("shulkerPreviewLockKey", String.valueOf(shulkerPreviewLockKey));
      props.setProperty("isChatModuleEnabled", String.valueOf(isChatModuleEnabled));
      props.setProperty("chatEditHud", String.valueOf(chatEditHud));
      props.setProperty("chatHudX", String.valueOf(chatHudX));
      props.setProperty("chatHudY", String.valueOf(chatHudY));
      props.setProperty("chatHudScale", String.valueOf(chatHudScale));
      props.setProperty("isChatUnlimitedHistoryEnabled", String.valueOf(isChatUnlimitedHistoryEnabled));
      props.setProperty("isChatRangeFilterEnabled", String.valueOf(isChatRangeFilterEnabled));
      props.setProperty("chatRangeFilterDistance", String.valueOf(chatRangeFilterDistance));
      props.setProperty("isChatBubblesEnabled", String.valueOf(isChatBubblesEnabled));
      props.setProperty("isChatRepeatCompactEnabled", String.valueOf(isChatRepeatCompactEnabled));
      props.setProperty("chatRepeatCountColor", String.valueOf(chatRepeatCountColor));
      props.setProperty("isHarmfulWordFilterEnabled", String.valueOf(isHarmfulWordFilterEnabled));
      props.setProperty("harmfulWordsList", harmfulWordsList);
      props.setProperty("isNotificationsEnabled", String.valueOf(isNotificationsEnabled));
      props.setProperty("isAppleSkinEnabled", String.valueOf(isAppleSkinEnabled));
      props.setProperty("isNotificationsAnimEnabled", String.valueOf(isNotificationsAnimEnabled));
      props.setProperty("guiAnimationDurationMs", String.valueOf(guiAnimationDurationMs));
      props.setProperty("clickGuiScale", String.valueOf(clickGuiScale));
      props.setProperty("clickGuiScaleV2", "1");
      props.setProperty("guiProfile", String.valueOf(guiType));
      props.setProperty("notificationsAnimDirection", String.valueOf(notificationsAnimDirection));
      props.setProperty("notificationsX", String.valueOf(notificationsX));
      props.setProperty("notificationsY", String.valueOf(notificationsY));
      props.setProperty("notificationsScale", String.valueOf(notificationsScale));
      props.setProperty("isSpeedDisplayEnabled", String.valueOf(isSpeedDisplayEnabled));
      props.setProperty("speedDisplayX", String.valueOf(speedDisplayX));
      props.setProperty("speedDisplayY", String.valueOf(speedDisplayY));
      props.setProperty("speedDisplayScale", String.valueOf(speedDisplayScale));
      props.setProperty("isBiomeDisplayEnabled", String.valueOf(isBiomeDisplayEnabled));
      props.setProperty("biomeDisplayX", String.valueOf(biomeDisplayX));
      props.setProperty("biomeDisplayY", String.valueOf(biomeDisplayY));
      props.setProperty("biomeDisplayScale", String.valueOf(biomeDisplayScale));
      props.setProperty("isEntityCounterEnabled", String.valueOf(isEntityCounterEnabled));
      props.setProperty("entityCounterX", String.valueOf(entityCounterX));
      props.setProperty("entityCounterY", String.valueOf(entityCounterY));
      props.setProperty("entityCounterScale", String.valueOf(entityCounterScale));
      props.setProperty("entityCounterCurrentChunkOnly", String.valueOf(entityCounterCurrentChunkOnly));
      props.setProperty("entityCounterShowPlayers", String.valueOf(entityCounterShowPlayers));
      props.setProperty("entityCounterShowHostile", String.valueOf(entityCounterShowHostile));
      props.setProperty("entityCounterShowAnimals", String.valueOf(entityCounterShowAnimals));
      props.setProperty("entityCounterShowItems", String.valueOf(entityCounterShowItems));
      props.setProperty("entityCounterShowTotal", String.valueOf(entityCounterShowTotal));
      props.setProperty("isDonutRegionsEnabled", String.valueOf(isDonutRegionsEnabled));
      props.setProperty("donutRegionsX", String.valueOf(donutRegionsX));
      props.setProperty("donutRegionsY", String.valueOf(donutRegionsY));
      props.setProperty("donutRegionsScale", String.valueOf(donutRegionsScale));
      props.setProperty("donutRegionsShowLegend", String.valueOf(donutRegionsShowLegend));
      props.setProperty("donutRegionsShowCoords", String.valueOf(donutRegionsShowCoords));
      props.setProperty("isIrlClockEnabled", String.valueOf(isIrlClockEnabled));
      props.setProperty("isIrlDateEnabled", String.valueOf(isIrlDateEnabled));
      props.setProperty("isIrlClock24Hour", String.valueOf(isIrlClock24Hour));
      props.setProperty("irlClockX", String.valueOf(irlClockX));
      props.setProperty("irlClockY", String.valueOf(irlClockY));
      props.setProperty("irlClockScale", String.valueOf(irlClockScale));
      props.setProperty("isTotemCounterEnabled", String.valueOf(isTotemCounterEnabled));
      props.setProperty("totemCounterX", String.valueOf(totemCounterX));
      props.setProperty("totemCounterY", String.valueOf(totemCounterY));
      props.setProperty("totemCounterScale", String.valueOf(totemCounterScale));
      props.setProperty("isArrayListEnabled", String.valueOf(isArrayListEnabled));
      props.setProperty("arrayListSortMode", String.valueOf(arrayListSortMode));
      props.setProperty("arrayListX", String.valueOf(arrayListX));
      props.setProperty("arrayListY", String.valueOf(arrayListY));
      props.setProperty("arrayListScale", String.valueOf(arrayListScale));
      props.setProperty("arrayListBackground", String.valueOf(arrayListBackground));
      props.setProperty("isArrowCounterEnabled", String.valueOf(isArrowCounterEnabled));
      props.setProperty("arrowCounterX", String.valueOf(arrowCounterX));
      props.setProperty("arrowCounterY", String.valueOf(arrowCounterY));
      props.setProperty("arrowCounterScale", String.valueOf(arrowCounterScale));
      props.setProperty("isReachDisplayEnabled", String.valueOf(isReachDisplayEnabled));
      props.setProperty("reachDisplayX", String.valueOf(reachDisplayX));
      props.setProperty("reachDisplayY", String.valueOf(reachDisplayY));
      props.setProperty("reachDisplayScale", String.valueOf(reachDisplayScale));
      props.setProperty("isServerInfoEnabled", String.valueOf(isServerInfoEnabled));
      props.setProperty("serverInfoX", String.valueOf(serverInfoX));
      props.setProperty("serverInfoY", String.valueOf(serverInfoY));
      props.setProperty("serverInfoScale", String.valueOf(serverInfoScale));
      props.setProperty("isPackDisplayEnabled", String.valueOf(isPackDisplayEnabled));
      props.setProperty("packDisplayX", String.valueOf(packDisplayX));
      props.setProperty("packDisplayY", String.valueOf(packDisplayY));
      props.setProperty("packDisplayScale", String.valueOf(packDisplayScale));
      props.setProperty("isTimeChangerEnabled", String.valueOf(isTimeChangerEnabled));
      props.setProperty("customTime", String.valueOf(customTime));

      for (Entry<String, Integer> entry : moduleKeybinds.entrySet()) {
         props.setProperty("keybind_" + entry.getKey(), String.valueOf(entry.getValue()));
      }

      props.setProperty("freelookKey", String.valueOf(freelookKey));
      props.setProperty("freelookToggleMode", String.valueOf(freelookToggleMode));
      props.setProperty("freelookShowOwnNametag", String.valueOf(freelookShowOwnNametag));
      props.setProperty("zoomKey", String.valueOf(zoomKey));
      props.setProperty("zoomToggleMode", String.valueOf(zoomToggleMode));
      props.setProperty("zoomLevel", String.valueOf(zoomLevel));
      props.setProperty("zoomScrollSensitivity", String.valueOf(zoomScrollSensitivity));
      props.setProperty("compassX", String.valueOf(compassX));
      props.setProperty("compassY", String.valueOf(compassY));
      props.setProperty("compassScale", String.valueOf(compassScale));
      props.setProperty("isArmorStatusEnabled", String.valueOf(isArmorStatusEnabled));
      props.setProperty("armorStatusScale", String.valueOf(armorStatusScale));
      props.setProperty("allTimeKills", String.valueOf(allTimeKills));
      props.setProperty("allTimeDeaths", String.valueOf(allTimeDeaths));
      props.setProperty("allTimeCrystalDeaths", String.valueOf(allTimeCrystalDeaths));
      props.setProperty("allTimePops", String.valueOf(allTimePops));
      props.setProperty("allTimeCrystalKills", String.valueOf(allTimeCrystalKills));
      props.setProperty("allTimeAnchorKills", String.valueOf(allTimeAnchorKills));
      props.setProperty("allTimeClicks", String.valueOf(allTimeClicks));
      props.setProperty("allTimeHits", String.valueOf(allTimeHits));
      props.setProperty("allTimeDamage", String.valueOf(allTimeDamage));
      props.setProperty("allTimeBlocksBroken", String.valueOf(allTimeBlocksBroken));
      props.setProperty("allTimeBlocksPlaced", String.valueOf(allTimeBlocksPlaced));
      props.setProperty("allTimeCrystalsPlaced", String.valueOf(allTimeCrystalsPlaced));
      props.setProperty("allTimeCrystalsBroken", String.valueOf(allTimeCrystalsBroken));
      props.setProperty("allTimeAnchorsPlaced", String.valueOf(allTimeAnchorsPlaced));
      props.setProperty("allTimeAnchorsBlown", String.valueOf(allTimeAnchorsBlown));
      props.setProperty("allTimeAnchorsCharged", String.valueOf(allTimeAnchorsCharged));
      props.setProperty("allTimePlayTimeTicks", String.valueOf(allTimePlayTimeTicks));
      props.setProperty("statsSeal", com.voidcyan.client.util.StatsSeal.of(sealedStatsText(props)));
      com.voidcyan.client.module.HudBox.save(props);
      com.voidcyan.client.module.HudAlign.save(props);
      props.setProperty("sessionBlocksBroken", String.valueOf(sessionBlocksBroken));
      props.setProperty("sessionBlocksPlaced", String.valueOf(sessionBlocksPlaced));
      props.setProperty("sessionCrystalsPlaced", String.valueOf(sessionCrystalsPlaced));
      props.setProperty("sessionCrystalsBroken", String.valueOf(sessionCrystalsBroken));
      props.setProperty("sessionAnchorsPlaced", String.valueOf(sessionAnchorsPlaced));
      props.setProperty("sessionAnchorsBlown", String.valueOf(sessionAnchorsBlown));
      props.setProperty("sessionAnchorsCharged", String.valueOf(sessionAnchorsCharged));
      props.setProperty("sessionPlayTimeTicks", String.valueOf(sessionPlayTimeTicks));
      props.setProperty("isCustomHitboxEnabled", String.valueOf(isCustomHitboxEnabled));
      props.setProperty("isCustomHitboxDynamic", String.valueOf(isCustomHitboxDynamic));
      props.setProperty("hitboxCornersOnly", String.valueOf(hitboxCornersOnly));
      props.setProperty("hitboxCornerLength", String.valueOf(hitboxCornerLength));
      props.setProperty("hitboxRed", String.valueOf(hitboxRed));
      props.setProperty("hitboxGreen", String.valueOf(hitboxGreen));
      props.setProperty("hitboxBlue", String.valueOf(hitboxBlue));
      props.setProperty("hitboxThickness", String.valueOf(hitboxThickness));
      props.setProperty("hitboxShowCrystal", String.valueOf(hitboxShowCrystal));
      props.setProperty("crystalHitboxRed", String.valueOf(crystalHitboxRed));
      props.setProperty("crystalHitboxGreen", String.valueOf(crystalHitboxGreen));
      props.setProperty("crystalHitboxBlue", String.valueOf(crystalHitboxBlue));
      props.setProperty("isDamageHeartsEnabled", String.valueOf(isDamageHeartsEnabled));
      props.setProperty("isHealthIndicatorsEnabled", String.valueOf(isHealthIndicatorsEnabled));
      props.setProperty("healthIndicatorsMode", String.valueOf(healthIndicatorsMode));
      props.setProperty("healthIndicatorsType", String.valueOf(healthIndicatorsType));
      props.setProperty("healthIndicatorsFuseAbsorption", String.valueOf(healthIndicatorsFuseAbsorption));
      props.setProperty("healthIndicatorsRange", String.valueOf(healthIndicatorsRange));
      props.setProperty("targetIndicatorMaxReach", String.valueOf(targetIndicatorMaxReach));
      props.setProperty("targetIndicatorSpinning", String.valueOf(targetIndicatorSpinning));
      props.setProperty("targetIndicatorSpinSpeed", String.valueOf(targetIndicatorSpinSpeed));
      props.setProperty("targetIndicatorHitReachOnly", String.valueOf(targetIndicatorHitReachOnly));
      props.setProperty("attackIndicatorEnabled", String.valueOf(attackIndicatorEnabled));
      props.setProperty("attackIndicatorOnlyPlayers", String.valueOf(attackIndicatorOnlyPlayers));
      props.setProperty("attackIndicatorAllowNonLiving", String.valueOf(attackIndicatorAllowNonLiving));
      props.setProperty("antiBot", String.valueOf(antiBot));
      props.setProperty("attackIndicatorAlwaysActive", String.valueOf(attackIndicatorAlwaysActive));
      props.setProperty("attackIndicatorGlow", String.valueOf(attackIndicatorGlow));
      props.setProperty("attackIndicatorHitFlash", String.valueOf(attackIndicatorHitFlash));
      props.setProperty("attackIndicatorSmooth", String.valueOf(attackIndicatorSmooth));
      props.setProperty("attackIndicatorStyle", attackIndicatorStyle);
      props.setProperty("attackIndicatorLiveTime", String.valueOf(attackIndicatorLiveTime));
      props.setProperty("isAttackHudEnabled", String.valueOf(isAttackHudEnabled));
      props.setProperty("attackHudMode", String.valueOf(attackHudMode));
      props.setProperty("attackHudSize", String.valueOf(attackHudSize));
      props.setProperty("attackHudX", String.valueOf(attackHudX));
      props.setProperty("attackHudY", String.valueOf(attackHudY));
      props.setProperty("attackIndicatorLegacyTexture", attackIndicatorLegacyTexture);
      props.setProperty("attackIndicatorLegacyRollSpeed", String.valueOf(attackIndicatorLegacyRollSpeed));
      props.setProperty("attackIndicatorLegacyScale", String.valueOf(attackIndicatorLegacyScale));
      props.setProperty("attackIndicatorTopkaRadius", String.valueOf(attackIndicatorTopkaRadius));
      props.setProperty("attackIndicatorTopkaSpeed", String.valueOf(attackIndicatorTopkaSpeed));
      props.setProperty("targetIndicatorLineThickness", String.valueOf(targetIndicatorLineThickness));
      props.setProperty("targetIndicatorLineLength", String.valueOf(targetIndicatorLineLength));
      props.setProperty("targetIndicatorOpacity", String.valueOf(targetIndicatorOpacity));
      props.setProperty("targetIndicatorColorMode", targetIndicatorColorMode);
      props.setProperty("targetIndicatorColor1", String.valueOf(targetIndicatorColor1));
      props.setProperty("targetIndicatorColor2", String.valueOf(targetIndicatorColor2));
      props.setProperty("targetIndicatorOrbType", targetIndicatorOrbType);
      props.setProperty("amethystFloatCount", String.valueOf(amethystFloatCount));
      props.setProperty("amethystFloating", String.valueOf(amethystFloating));
      props.setProperty("orbCount", String.valueOf(orbCount));
      props.setProperty("orbFloating", String.valueOf(orbFloating));
      props.setProperty("targetIndicatorPosition", targetIndicatorPosition);
      props.setProperty("damageHeartsShowPlayers", String.valueOf(DamageHeartsModule.showPlayers));
      props.setProperty("damageHeartsShowHostile", String.valueOf(DamageHeartsModule.showHostile));
      props.setProperty("damageHeartsShowPassive", String.valueOf(DamageHeartsModule.showPassive));
      props.setProperty("damageHeartsShowAnimals", String.valueOf(DamageHeartsModule.showAnimals));
      props.setProperty("damageHeartsShowBosses", String.valueOf(DamageHeartsModule.showBosses));
      props.setProperty("damageHeartsHeartScale", String.valueOf(DamageHeartsModule.heartScale));
      props.setProperty("damageHeartsFadeTime", String.valueOf(DamageHeartsModule.fadeTime));
      props.setProperty("damageHeartsLifetime", String.valueOf(DamageHeartsModule.lifetime));
      props.setProperty("damageHeartsRainbowMode", String.valueOf(DamageHeartsModule.rainbowMode));
      props.setProperty("damageHeartsShowNumeric", String.valueOf(DamageHeartsModule.showNumeric));
      props.setProperty("damageHeartsRotationSpeed", String.valueOf(DamageHeartsModule.rotationSpeed));
      props.setProperty("damageHeartsRenderDistance", String.valueOf(DamageHeartsModule.renderDistance));
      props.setProperty("damageHeartsCombineDelayMs", String.valueOf(DamageHeartsModule.combineDelayMs));
      props.setProperty("damageHeartsGoldenHeartsMode", String.valueOf(DamageHeartsModule.goldenHeartsMode));
      props.setProperty("damageHeartsShowHearts", String.valueOf(DamageHeartsModule.showHearts));
      props.setProperty("damageHeartsNumberStyle", String.valueOf(DamageHeartsModule.numberStyle));
      props.setProperty("damageHeartsNumberScale", String.valueOf(DamageHeartsModule.numberScale));
      props.setProperty("armorStatusX", String.valueOf(armorStatusX));
      props.setProperty("armorStatusY", String.valueOf(armorStatusY));
      props.setProperty("armorStatusDisplayMode", String.valueOf(armorStatusDisplayMode));
      props.setProperty("armorStatusShowDurabilityBar", String.valueOf(armorStatusShowDurabilityBar));
      props.setProperty("armorStatusDurabilityBarColor", String.valueOf(armorStatusDurabilityBarColor));
      props.setProperty("armorStatusShowEmptySlots", String.valueOf(armorStatusShowEmptySlots));
      props.setProperty("armorStatusVanillaSlots", String.valueOf(armorStatusVanillaSlots));
      props.setProperty("armorStatusOrientation", String.valueOf(armorStatusOrientation));
      props.setProperty("armorStatusWarningThreshold", String.valueOf(armorStatusWarningThreshold));
      props.setProperty("armorStatusWarningSound", String.valueOf(armorStatusWarningSound));
      props.setProperty("armorStatusTransparentBg", String.valueOf(armorStatusTransparentBg));
      props.setProperty("armorStatusWarningSoundFile", armorStatusWarningSoundFile);
      props.setProperty("lowHealthAlarmSoundFile", lowHealthAlarmSoundFile);
      props.setProperty("isKeyboardSoundsEnabled", String.valueOf(isKeyboardSoundsEnabled));
      props.setProperty("playerModelOthers", String.valueOf(playerModelOthers));
      props.setProperty("playerModelHideArmor", String.valueOf(playerModelHideArmor));
      props.setProperty("playerModelHideHeld", String.valueOf(playerModelHideHeld));
      props.setProperty("isScoreboardEnabled", String.valueOf(isScoreboardEnabled));
      props.setProperty("scoreboardOffsetX", String.valueOf(scoreboardOffsetX));
      props.setProperty("scoreboardOffsetY", String.valueOf(scoreboardOffsetY));
      props.setProperty("scoreboardColor", String.valueOf(scoreboardColor));
      props.setProperty("scoreboardScale", String.valueOf(scoreboardScale));
      props.setProperty("tabListScale", String.valueOf(tabListScale));
      props.setProperty("keyboardSoundsFile", keyboardSoundsFile);
      props.setProperty("keyboardSoundsEveryKey", String.valueOf(keyboardSoundsEveryKey));
      props.setProperty("keyboardSoundsVolume", String.valueOf(keyboardSoundsVolume));
      props.setProperty("potWarnSoundFile", potWarnSoundFile);
      props.setProperty("zoomSmoothAnimation", String.valueOf(zoomSmoothAnimation));
      props.setProperty("zoomAnimationSpeed", String.valueOf(zoomAnimationSpeed));
      FeatureModules.save(props);
      com.voidcyan.client.more.MoreModules.save(props);
      props.setProperty("editGuiKey", String.valueOf(editGuiKey));
      props.setProperty("targetHudX", String.valueOf(targetHudX));
      props.setProperty("targetHudY", String.valueOf(targetHudY));
      props.setProperty("targetHudScale", String.valueOf(targetHudScale));
      props.setProperty("targetHudMmoArmorDisplay", String.valueOf(targetHudMmoArmorDisplay));
      props.setProperty("targetHudMmoArmorX", String.valueOf(targetHudMmoArmorX));
      props.setProperty("targetHudMmoArmorY", String.valueOf(targetHudMmoArmorY));
      props.setProperty("targetHudMmoArmorScale", String.valueOf(targetHudMmoArmorScale));
      props.setProperty("targetHudResetKeybind", String.valueOf(targetHudResetKeybind));
      props.setProperty("statsHudX", String.valueOf(statsHudX));
      props.setProperty("statsHudY", String.valueOf(statsHudY));
      props.setProperty("statsHudScale", String.valueOf(statsHudScale));
      props.setProperty("statsHudShowKills", String.valueOf(statsHudShowKills));
      props.setProperty("statsHudShowDeaths", String.valueOf(statsHudShowDeaths));
      props.setProperty("statsHudShowKD", String.valueOf(statsHudShowKD));
      props.setProperty("statsHudShowPops", String.valueOf(statsHudShowPops));
      props.setProperty("statsHudShowClicks", String.valueOf(statsHudShowClicks));
      props.setProperty("statsHudShowHits", String.valueOf(statsHudShowHits));
      props.setProperty("statsHudShowAttributeSwap", String.valueOf(statsHudShowAttributeSwap));
      props.setProperty("statsHudShowAccuracy", String.valueOf(statsHudShowAccuracy));
      props.setProperty("statsHudShowDamage", String.valueOf(statsHudShowDamage));
      props.setProperty("statsHudShowBlocksBroken", String.valueOf(statsHudShowBlocksBroken));
      props.setProperty("statsHudShowBlocksPlaced", String.valueOf(statsHudShowBlocksPlaced));
      props.setProperty("statsHudShowCrystalsPlaced", String.valueOf(statsHudShowCrystalsPlaced));
      props.setProperty("statsHudShowCrystalsBroken", String.valueOf(statsHudShowCrystalsBroken));
      props.setProperty("statsHudShowAnchorsPlaced", String.valueOf(statsHudShowAnchorsPlaced));
      props.setProperty("statsHudShowAnchorsBlown", String.valueOf(statsHudShowAnchorsBlown));
      props.setProperty("statsHudShowAnchorsCharged", String.valueOf(statsHudShowAnchorsCharged));
      props.setProperty("statsHudShowCrystalKills", String.valueOf(statsHudShowCrystalKills));
      props.setProperty("statsHudShowCrystalDeaths", String.valueOf(statsHudShowCrystalDeaths));
      props.setProperty("statsHudShowAnchors", String.valueOf(statsHudShowAnchors));
      props.setProperty("statsHudShowTime", String.valueOf(statsHudShowTime));
      props.setProperty("statsHudStatMode", String.valueOf(statsHudStatMode));
      props.setProperty("statsHudShowInMultiplayer", String.valueOf(statsHudShowInMultiplayer));
      props.setProperty("targetHudShowArmor", String.valueOf(targetHudShowArmor));
      props.setProperty("targetHudShowArmorDurability", String.valueOf(targetHudShowArmorDurability));
      props.setProperty("targetHudShowEnemyCrucials", String.valueOf(targetHudShowEnemyCrucials));
      props.setProperty("targetHudShowEnemyPearls", String.valueOf(targetHudShowEnemyPearls));
      props.setProperty("targetHudShowEnemyGapples", String.valueOf(targetHudShowEnemyGapples));
      props.setProperty("targetHudShowEnemyCobwebs", String.valueOf(targetHudShowEnemyCobwebs));
      props.setProperty("targetHudShowEnemyTotems", String.valueOf(targetHudShowEnemyTotems));
      props.setProperty("targetHudShowEnemyPops", String.valueOf(targetHudShowEnemyPops));
      props.setProperty("targetHudShowEnemyWindCharges", String.valueOf(targetHudShowEnemyWindCharges));
      props.setProperty("targetHudShowEnemyWindChargesUsed", String.valueOf(targetHudShowEnemyWindChargesUsed));
      props.setProperty("targetHudShowEnemyHealthPots", String.valueOf(targetHudShowEnemyHealthPots));
      props.setProperty("targetHudStickyEnabled", String.valueOf(targetHudStickyEnabled));
      props.setProperty("targetHudStickyDuration", String.valueOf(targetHudStickyDuration));
      props.setProperty("targetHudAboveHead", String.valueOf(targetHudAboveHead));
      props.setProperty("targetHudAboveHeadScale", String.valueOf(targetHudAboveHeadScale));
      props.setProperty("enemyCrucialsHudX", String.valueOf(enemyCrucialsHudX));
      props.setProperty("enemyCrucialsHudY", String.valueOf(enemyCrucialsHudY));
      props.setProperty("enemyCrucialsHudScale", String.valueOf(enemyCrucialsHudScale));
      props.setProperty("isPotionStatusEnabled", String.valueOf(isPotionStatusEnabled));
      props.setProperty("potionStatusX", String.valueOf(potionStatusX));
      props.setProperty("potionStatusY", String.valueOf(potionStatusY));
      props.setProperty("potionStatusScale", String.valueOf(potionStatusScale));
      props.setProperty("potionStatusOrientation", String.valueOf(potionStatusOrientation));
      props.setProperty("potionStatusShowDuration", String.valueOf(potionStatusShowDuration));
      props.setProperty("potionStatusShowAmplifier", String.valueOf(potionStatusShowAmplifier));
      props.setProperty("potionStatusStyle", String.valueOf(potionStatusStyle));
      props.setProperty("isBlockIndicatorEnabled", String.valueOf(isBlockIndicatorEnabled));
      props.setProperty("blockIndicatorX", String.valueOf(blockIndicatorX));
      props.setProperty("blockIndicatorY", String.valueOf(blockIndicatorY));
      props.setProperty("blockIndicatorScale", String.valueOf(blockIndicatorScale));
      BlockIndicatorManager.save(props);
      com.voidcyan.client.module.ChatPlus.save(props);
      com.voidcyan.client.module.SuppliesHud.save(props);
      com.voidcyan.client.module.ElytraHud.save(props);
      com.voidcyan.client.module.PopTags.save(props);
      com.voidcyan.client.module.ShieldTimer.save(props);
      com.voidcyan.client.module.KillFeed.save(props);
      com.voidcyan.client.module.KillStreak.save(props);
      com.voidcyan.client.module.LightLevelOverlay.save(props);
      com.voidcyan.client.module.SessionRecap.save(props);
      props.setProperty("isCustomCrosshairEnabled", String.valueOf(isCustomCrosshairEnabled));
      props.setProperty("crosshairStyle", String.valueOf(crosshairStyle));
      props.setProperty("crosshairPixels", crosshairPixels == null ? "" : crosshairPixels);
      props.setProperty("crosshairElytra", String.valueOf(crosshairElytra));
      com.voidcyan.client.module.CrosshairTargets.save(props);
      props.setProperty("crosshairRed", String.valueOf(crosshairRed));
      props.setProperty("crosshairGreen", String.valueOf(crosshairGreen));
      props.setProperty("crosshairBlue", String.valueOf(crosshairBlue));
      props.setProperty("crosshairAlpha", String.valueOf(crosshairAlpha));
      props.setProperty("crosshairSize", String.valueOf(crosshairSize));
      props.setProperty("crosshairThickness", String.valueOf(crosshairThickness));
      props.setProperty("crosshairDot", String.valueOf(crosshairDot));
      props.setProperty("isCustomF3Enabled", String.valueOf(isCustomF3Enabled));
      CustomF3Manager.save(props);
      DeathInfoManager.save(props);
      props.setProperty("isDeathInfoEnabled", String.valueOf(isDeathInfoEnabled));
      props.setProperty("deathInfoShowOnScreen", String.valueOf(deathInfoShowOnScreen));
      props.setProperty("deathInfoX", String.valueOf(deathInfoX));
      props.setProperty("deathInfoY", String.valueOf(deathInfoY));
      props.setProperty("deathInfoScale", String.valueOf(deathInfoScale));
      props.setProperty("lastDeathX", String.valueOf(lastDeathX));
      props.setProperty("lastDeathY", String.valueOf(lastDeathY));
      props.setProperty("lastDeathZ", String.valueOf(lastDeathZ));
      props.setProperty("lastDeathDimension", lastDeathDimension);
      props.setProperty("lastDeathTime", String.valueOf(lastDeathTime));
      props.setProperty("hasDeathInfo", String.valueOf(hasDeathInfo));
      props.setProperty("isWaypointsEnabled", String.valueOf(isWaypointsEnabled));
      props.setProperty("waypointBeams", String.valueOf(waypointBeams));
      props.setProperty("waypointHighlight", String.valueOf(waypointHighlight));
      props.setProperty("waypointAnimate", String.valueOf(waypointAnimate));
      props.setProperty("waypointMarkers", String.valueOf(waypointMarkers));
      props.setProperty("waypointArrows", String.valueOf(waypointArrows));
      props.setProperty("waypointNames", String.valueOf(waypointNames));
      props.setProperty("waypointCoordsOnLook", String.valueOf(waypointCoordsOnLook));
      props.setProperty("waypointOnlyLook", String.valueOf(waypointOnlyLook));
      props.setProperty("waypointMarkerScale", String.valueOf(waypointMarkerScale));
      props.setProperty("waypointBeamWidth", String.valueOf(waypointBeamWidth));
      props.setProperty("waypointMaxDistance", String.valueOf(waypointMaxDistance));
      props.setProperty("isTpsDisplayEnabled", String.valueOf(isTpsDisplayEnabled));
      props.setProperty("tpsDisplayX", String.valueOf(tpsDisplayX));
      props.setProperty("tpsDisplayY", String.valueOf(tpsDisplayY));
      props.setProperty("tpsDisplayScale", String.valueOf(tpsDisplayScale));
      props.setProperty("isStopwatchEnabled", String.valueOf(isStopwatchEnabled));
      props.setProperty("stopwatchRunning", String.valueOf(stopwatchRunning));
      props.setProperty("stopwatchKey", String.valueOf(stopwatchKey));
      props.setProperty("stopwatchX", String.valueOf(stopwatchX));
      props.setProperty("stopwatchY", String.valueOf(stopwatchY));
      props.setProperty("stopwatchScale", String.valueOf(stopwatchScale));
      props.setProperty("stopwatchBackground", String.valueOf(stopwatchBackground));
      props.setProperty("isTextHudEnabled", String.valueOf(isTextHudEnabled));
      props.setProperty("textHudString", textHudString != null ? textHudString : "Custom Text");
      props.setProperty("textHudTextColor", String.valueOf(textHudTextColor));
      props.setProperty("textHudBgColor", String.valueOf(textHudBgColor));
      props.setProperty("textHudBgAlpha", String.valueOf(textHudBgAlpha));
      props.setProperty("textHudX", String.valueOf(textHudX));
      props.setProperty("textHudY", String.valueOf(textHudY));
      props.setProperty("textHudScale", String.valueOf(textHudScale));
      props.setProperty("isWatermarkEnabled", String.valueOf(isWatermarkEnabled));
      props.setProperty("watermarkX", String.valueOf(watermarkX));
      props.setProperty("watermarkY", String.valueOf(watermarkY));
      props.setProperty("watermarkScale", String.valueOf(watermarkScale));
      props.setProperty("watermarkAnimatedColor", String.valueOf(watermarkAnimatedColor));
      props.setProperty("watermarkUseThemeColor", String.valueOf(watermarkUseThemeColor));
      props.setProperty("watermarkCustomColor", String.valueOf(watermarkCustomColor));
      props.setProperty("watermarkCorner", String.valueOf(watermarkCorner));
      props.setProperty("menuLogoCorner", String.valueOf(menuLogoCorner));
      props.setProperty("isKeybindsDisplayEnabled", String.valueOf(isKeybindsDisplayEnabled));
      props.setProperty("keybindsHudX", String.valueOf(keybindsHudX));
      props.setProperty("keybindsHudY", String.valueOf(keybindsHudY));
      props.setProperty("keybindsHudScale", String.valueOf(keybindsHudScale));
      props.setProperty("isFpsGraphEnabled", String.valueOf(isFpsGraphEnabled));
      props.setProperty("fpsGraphX", String.valueOf(fpsGraphX));
      props.setProperty("fpsGraphY", String.valueOf(fpsGraphY));
      props.setProperty("fpsGraphScale", String.valueOf(fpsGraphScale));
      props.setProperty("showFpsAvg", String.valueOf(showFpsAvg));
      props.setProperty("showFpsMinMax", String.valueOf(showFpsMinMax));
      props.setProperty("showFps1Percent", String.valueOf(showFps1Percent));
      props.setProperty("showFps01Percent", String.valueOf(showFps01Percent));
      props.setProperty("isTotemTraceEnabled", String.valueOf(isTotemTraceEnabled));
      props.setProperty("totemTraceDuration", String.valueOf(totemTraceDuration));
      props.setProperty("totemTraceColorRed", String.valueOf(totemTraceColorRed));
      props.setProperty("totemTraceColorGreen", String.valueOf(totemTraceColorGreen));
      props.setProperty("totemTraceColorBlue", String.valueOf(totemTraceColorBlue));
      props.setProperty("totemTraceColorAlpha", String.valueOf(totemTraceColorAlpha));
      props.setProperty("totemTraceShowColor", String.valueOf(totemTraceShowColor));
      props.setProperty("totemTraceShowArmor", String.valueOf(totemTraceShowArmor));
      props.setProperty("totemTraceDetectSelf", String.valueOf(totemTraceDetectSelf));
      props.setProperty("totemTraceDetectOthers", String.valueOf(totemTraceDetectOthers));
      props.setProperty("isPlayerTrailEnabled", String.valueOf(isPlayerTrailEnabled));
      props.setProperty("playerTrailShowSelf", String.valueOf(playerTrailShowSelf));
      props.setProperty("playerTrailShowOthers", String.valueOf(playerTrailShowOthers));
      props.setProperty("playerTrailColor", String.valueOf(playerTrailColor));
      props.setProperty("playerTrailColorR", String.valueOf(playerTrailColorR));
      props.setProperty("playerTrailColorG", String.valueOf(playerTrailColorG));
      props.setProperty("playerTrailColorB", String.valueOf(playerTrailColorB));
      props.setProperty("playerTrailDuration", String.valueOf(playerTrailDuration));
      props.setProperty("playerTrailAnchor", String.valueOf(playerTrailAnchor));
      props.setProperty("playerTrailStyle", String.valueOf(playerTrailStyle));
      props.setProperty("playerTrailHideTeleports", String.valueOf(playerTrailHideTeleports));
      props.setProperty("playerTrailTeleportDistance", String.valueOf(playerTrailTeleportDistance));
      props.setProperty("playerTrailClearOnTeleport", String.valueOf(playerTrailClearOnTeleport));
      StopwatchManager.save(props);
      props.setProperty("isTntTimerEnabled", String.valueOf(isTntTimerEnabled));
      props.setProperty("tntTimerMaxDistance", String.valueOf(TntTimerRenderer.maxDistance));
      props.setProperty("isBigHeadEnabled", String.valueOf(isBigHeadEnabled));
      props.setProperty("bigHeadSelf", String.valueOf(bigHeadSelf));
      props.setProperty("bigHeadFriends", String.valueOf(bigHeadFriends));
      props.setProperty("bigHeadOthers", String.valueOf(bigHeadOthers));
      props.setProperty("bigHeadScale", String.valueOf(bigHeadScale));
      props.setProperty("isChinaHatEnabled", String.valueOf(isChinaHatEnabled));
      props.setProperty("chinaHatRed", String.valueOf(chinaHatRed));
      props.setProperty("chinaHatGreen", String.valueOf(chinaHatGreen));
      props.setProperty("chinaHatBlue", String.valueOf(chinaHatBlue));
      props.setProperty("chinaHatFilled", String.valueOf(chinaHatFilled));
      props.setProperty("chinaHatSize", String.valueOf(chinaHatSize));
      props.setProperty("chinaHatStyle", String.valueOf(chinaHatStyle));
      props.setProperty("chinaHatThemeColor", String.valueOf(chinaHatThemeColor));
      props.setProperty("chinaHatColor2", String.valueOf(chinaHatColor2));
      props.setProperty("chinaHatTransparency", String.valueOf(chinaHatTransparency));
      props.setProperty("chinaHatHeight", String.valueOf(chinaHatHeight));
      props.setProperty("chinaHatSpin", String.valueOf(chinaHatSpin));
      props.setProperty("chinaHatRim", String.valueOf(chinaHatRim));
      props.setProperty("chinaHatFullBright", String.valueOf(chinaHatFullBright));
      props.setProperty("chinaHatShowOn", String.valueOf(chinaHatShowOn));
      props.setProperty("is3dUiEnabled", String.valueOf(is3dUiEnabled));
      props.setProperty("threeDUiAngle", String.valueOf(threeDUiAngle));
      props.setProperty("threeDUiDepth", String.valueOf(threeDUiDepth));
      props.setProperty("threeDUiFollowMouse", String.valueOf(threeDUiFollowMouse));
      props.setProperty("threeDUiAnimate", String.valueOf(threeDUiAnimate));
      props.setProperty("threeDUiStyle", String.valueOf(threeDUiStyle));
      props.setProperty("threeDUiThirdPerson", String.valueOf(threeDUiThirdPerson));
      props.setProperty("threeDUiFacing", String.valueOf(threeDUiFacing));
      props.setProperty("isPlayerEffectEnabled", String.valueOf(isPlayerEffectEnabled));
      com.voidcyan.client.module.HudAnim.save(props);
      props.setProperty("playerEffectRed", String.valueOf(playerEffectRed));
      props.setProperty("playerEffectGreen", String.valueOf(playerEffectGreen));
      props.setProperty("playerEffectBlue", String.valueOf(playerEffectBlue));
      props.setProperty("playerEffectSize", String.valueOf(playerEffectSize));
      props.setProperty("playerEffectSpin", String.valueOf(playerEffectSpin));
      props.setProperty("playerEffectOpacity", String.valueOf(playerEffectOpacity));
      props.setProperty("playerEffectOthers", String.valueOf(playerEffectOthers));
      props.setProperty("playerEffectStyle", String.valueOf(playerEffectStyle));
      props.setProperty("playerEffectUseTheme", String.valueOf(playerEffectUseTheme));
      props.setProperty("playerEffectGround", String.valueOf(playerEffectGround));
      props.setProperty("jumpEffectEnabled", String.valueOf(jumpEffectEnabled));
      props.setProperty("jumpEffectStyle", String.valueOf(jumpEffectStyle));
      com.voidcyan.client.cosmetic.Cosmetics.save(props);
      com.voidcyan.client.module.IslandHud.save(props);
      com.voidcyan.client.module.FlowerField.save(props);
      com.voidcyan.client.module.CustomSky.save(props);
      com.voidcyan.client.module.Drugs.save(props);
      com.voidcyan.client.util.ClickSounds.save(props);
      com.voidcyan.client.cosmetic.CosmeticSync.save(props);
      com.voidcyan.client.module.Minimap.save(props);
      com.voidcyan.client.module.NowPlaying.save(props);
      com.voidcyan.client.module.PlayerShaderFill.save(props);
      com.voidcyan.client.module.WorldMap.save(props);
      props.setProperty("chessInvites", String.valueOf(com.voidcyan.client.chess.ChessNet.acceptInvites));
      props.setProperty("chessFriendsOnly", String.valueOf(com.voidcyan.client.chess.ChessNet.friendsOnly));
      props.setProperty("chessAutoSave", String.valueOf(com.voidcyan.client.chess.ChessArchive.autoSave));
      props.setProperty("beeDashBest", String.valueOf(com.voidcyan.client.screen.BeeDashScreen.best));
      com.voidcyan.client.screen.PerGuiStyles.save(props);
      com.voidcyan.client.screen.SettingsStyle.save(props);
      com.voidcyan.client.screen.CardsLook.save(props);
      com.voidcyan.client.screen.StandardLook.save(props);
      com.voidcyan.client.screen.OrbitLook.save(props);
      com.voidcyan.client.screen.GuiLook.save(props);
      com.voidcyan.client.module.VisualTweaks.save(props);
      props.setProperty("foldedSections", com.voidcyan.client.screen.BaseSettingsScreen.foldedString());
      com.voidcyan.client.util.ClientFonts.save(props);
      com.voidcyan.client.screen.GuiParts.save(props);
      com.voidcyan.client.module.KillEffects.save(props);
      props.setProperty("jumpEffectUseTheme", String.valueOf(jumpEffectUseTheme));
      props.setProperty("jumpEffectRed", String.valueOf(jumpEffectRed));
      props.setProperty("jumpEffectGreen", String.valueOf(jumpEffectGreen));
      props.setProperty("jumpEffectBlue", String.valueOf(jumpEffectBlue));
      props.setProperty("jumpEffectSize", String.valueOf(jumpEffectSize));
      props.setProperty("jumpEffectDuration", String.valueOf(jumpEffectDuration));
      props.setProperty("hitParticlesEnabled", String.valueOf(hitParticlesEnabled));
      props.setProperty("hitParticleStyle", String.valueOf(hitParticleStyle));
      props.setProperty("hitParticleCount", String.valueOf(hitParticleCount));
      props.setProperty("hitParticleSize", String.valueOf(hitParticleSize));
      props.setProperty("hitParticleShardColor", String.valueOf(hitParticleShardColor));
      props.setProperty("isInvHighlightEnabled", String.valueOf(isInvHighlightEnabled));
      props.setProperty("invHighlightItems", invHighlightItems != null ? invHighlightItems : "minecraft:totem_of_undying");
      props.setProperty("invHighlightRed", String.valueOf(invHighlightRed));
      props.setProperty("invHighlightGreen", String.valueOf(invHighlightGreen));
      props.setProperty("invHighlightBlue", String.valueOf(invHighlightBlue));
      props.setProperty("isMouseStrokesEnabled", String.valueOf(isMouseStrokesEnabled));
      props.setProperty("mouseStrokesX", String.valueOf(mouseStrokesX));
      props.setProperty("mouseStrokesY", String.valueOf(mouseStrokesY));
      props.setProperty("mouseStrokesScale", String.valueOf(mouseStrokesScale));
      props.setProperty("mouseStrokesShowCross", String.valueOf(mouseStrokesShowCross));
      props.setProperty("mouseStrokesSensitivity", String.valueOf(mouseStrokesSensitivity));
      props.setProperty("mouseStrokesSymbolRed", String.valueOf(mouseStrokesSymbolRed));
      props.setProperty("mouseStrokesSymbolGreen", String.valueOf(mouseStrokesSymbolGreen));
      props.setProperty("mouseStrokesSymbolBlue", String.valueOf(mouseStrokesSymbolBlue));
      props.setProperty("mouseStrokesBoxRed", String.valueOf(mouseStrokesBoxRed));
      props.setProperty("isTransparentShieldEnabled", String.valueOf(isTransparentShieldEnabled));
      props.setProperty("transparentShieldOpacity", String.valueOf(transparentShieldOpacity));
      props.setProperty("isLogoutSpotsEnabled", String.valueOf(isLogoutSpotsEnabled));
      props.setProperty("logoutSpotsDetectDisappears", String.valueOf(logoutSpotsDetectDisappears));
      props.setProperty("logoutSpotsLeaveMessages", String.valueOf(logoutSpotsLeaveMessages));
      props.setProperty("logoutSpotsIgnoreFriends", String.valueOf(logoutSpotsIgnoreFriends));
      props.setProperty("logoutSpotsCreateWaypoints", String.valueOf(logoutSpotsCreateWaypoints));
      props.setProperty("logoutSpotsSaveRotation", String.valueOf(logoutSpotsSaveRotation));
      props.setProperty("logoutSpotsSaveHeldItem", String.valueOf(logoutSpotsSaveHeldItem));
      props.setProperty("logoutSpotsSound", String.valueOf(logoutSpotsSound));
      props.setProperty("logoutSpotsRemoveOnRejoin", String.valueOf(logoutSpotsRemoveOnRejoin));
      props.setProperty("logoutSpotsThroughWalls", String.valueOf(logoutSpotsThroughWalls));
      props.setProperty("logoutSpotsExpireMinutes", String.valueOf(logoutSpotsExpireMinutes));
      props.setProperty("primaryColorR", String.valueOf(primaryColorR));
      props.setProperty("primaryColorG", String.valueOf(primaryColorG));
      props.setProperty("primaryColorB", String.valueOf(primaryColorB));
      props.setProperty("secondaryColorR", String.valueOf(secondaryColorR));
      props.setProperty("secondaryColorG", String.valueOf(secondaryColorG));
      props.setProperty("secondaryColorB", String.valueOf(secondaryColorB));
      props.setProperty("rgbChromaEnabled", String.valueOf(rgbChromaEnabled));
      props.setProperty("colorTheme", colorTheme);
      props.setProperty("rgbSpeed", String.valueOf(rgbSpeed));
      props.setProperty("hudFpsLimit", String.valueOf(hudFpsLimit));
      props.setProperty("friendGreenNameTagsEnabled", String.valueOf(isFriendGreenNameTagsEnabled));
      props.setProperty("safeModeEnabled", String.valueOf(safeModeEnabled));
      props.setProperty("nameTagItemsEnabled", String.valueOf(isNameTagItemsEnabled));
      props.setProperty("nameTagItemsDisplayMode", String.valueOf(nameTagItemsDisplayMode));
      props.setProperty("nameTagItemsGreyWhenUsing", String.valueOf(nameTagItemsGreyWhenUsing));
      props.setProperty("nameTagItemsShowMainHand", String.valueOf(nameTagItemsShowMainHand));
      props.setProperty("nameTagItemsShowOffHand", String.valueOf(nameTagItemsShowOffHand));
      props.setProperty("nameTagItemsShowTotemPop", String.valueOf(nameTagItemsShowTotemPop));
      props.setProperty("nameTagItemsShowArmor", String.valueOf(nameTagItemsShowArmor));
      props.setProperty("nameTagItemsShowDurability", String.valueOf(nameTagItemsShowDurability));
      props.setProperty("nameTagItemsShowSelf", String.valueOf(nameTagItemsShowSelf));
      props.setProperty("nameTagItemsOnlyFriends", String.valueOf(nameTagItemsOnlyFriends));
      props.setProperty("nameTagItemsScale", String.valueOf(nameTagItemsScale));
      props.setProperty("friends", String.join(",", friends));

      try {
         CONFIG_FILE.getParentFile().mkdirs();

         try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
            props.store(writer, "Void Cyan Client Config");
         }
      } catch (IOException var6) {
         var6.printStackTrace();
      }
   }

   public static PlayerEntity findTargetPlayer(int id, String name) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world == null) {
         return null;
      } else {
         return client.world.getEntityById(id) instanceof PlayerEntity player ? player : null;
      }
   }

   private static final Pattern CHAT_SENDER_PATTERN = Pattern.compile("^<([A-Za-z0-9_]{1,16})>");

   public static String extractChatSender(String plain) {
      plain = com.voidcyan.client.module.ChatPlus.stripStamp(plain);
      Matcher m = CHAT_SENDER_PATTERN.matcher(plain);
      if (m.find()) return m.group(1);
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world == null) return null;
      for (PlayerEntity p : client.world.getPlayers()) {
         // Real profile name first, then the displayed name (NameProtect can change getName())
         for (String n : new String[]{p.getGameProfile().name(), p.getName().getString()}) {
            int i = plain.indexOf(n);
            if (n.isEmpty() || i < 0 || i >= 40) continue;
            String rest = plain.substring(i + n.length()).stripLeading();
            if (rest.startsWith(":") || rest.startsWith("»") || rest.startsWith(">") || rest.startsWith("→") || rest.startsWith("|")) return n;
         }
      }

      // Players too far away to be loaded are still in the tab list
      if (client.getNetworkHandler() != null) {
         for (net.minecraft.client.network.PlayerListEntry e : client.getNetworkHandler().getPlayerList()) {
            String n = e.getProfile().name();
            if (n == null || n.isEmpty()) continue;
            int i = plain.indexOf(n);
            if (i < 0 || i >= 40) continue;
            String rest = plain.substring(i + n.length()).stripLeading();
            if (rest.startsWith(":") || rest.startsWith("»") || rest.startsWith(">") || rest.startsWith("→") || rest.startsWith("|")) return n;
         }
      }

      return null;
   }

   public static String chatBody(String plain, String sender) {
      String rest = plain.substring(plain.indexOf(sender) + sender.length()).stripLeading();
      return rest.replaceFirst("^[:»>→|]\s*", "");
   }

   public static String peerNickFor(String name) {
      if (!isPeerNickEnabled || name == null) return null;
      if (peerNickMode == 1) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (peerNickEveryone.isBlank() || mc.player != null && mc.player.getGameProfile().name().equalsIgnoreCase(name)) return null;
         return peerNickEveryone.trim();
      }
      if (peerNicknames.isEmpty()) return null;
      for (String pair : peerNicknames.split(",")) {
         int i = pair.indexOf('=');
         if (i > 0 && pair.substring(0, i).trim().equalsIgnoreCase(name)) {
            String nick = pair.substring(i + 1).trim();
            return nick.isEmpty() ? null : nick;
         }
      }

      return null;
   }

   /**
    * Chat Range Filter: true if the player who sent a message is within the range. Your own messages always show; a
    * player who isn't loaded around you is farther than any range (but a name that isn't a player at all, like a
    * server announcement, still shows).
    */
   private static final java.util.Map<Text, Text> PEER_NICK_CACHE = new java.util.HashMap<>();
   private static int peerNickCacheVersion;

   /** Changes whenever the nicks would come out differently (settings, or who's online for Everyone). */
   public static int peerNickVersion() {
      MinecraftClient mc = MinecraftClient.getInstance();
      int online = peerNickMode == 1 && mc.getNetworkHandler() != null ? mc.getNetworkHandler().getPlayerList().size() : 0;
      return java.util.Objects.hash(isPeerNickEnabled, peerNickMode, peerNicknames, peerNickEveryone, online);
   }

   /** Any text with player names in it (floating name tags, armor stand names) with the Peer Nicks swapped in; cached. */
   public static Text peerNickText(Text text) {
      if (!isPeerNickEnabled || text == null) return text;
      int v = peerNickVersion();
      if (v != peerNickCacheVersion || PEER_NICK_CACHE.size() > 512) {
         PEER_NICK_CACHE.clear();
         peerNickCacheVersion = v;
      }
      Text done = PEER_NICK_CACHE.get(text);
      if (done != null) return done;
      // Any case, and with old § color codes between the letters
      String plain = text.getString();
      if (plain.indexOf('§') >= 0) plain = plain.replaceAll("§.", "");
      plain = plain.toLowerCase(java.util.Locale.ROOT);
      Text out = text;
      for (String[] pair : peerNickPairs()) {
         if (plain.contains(pair[0].toLowerCase(java.util.Locale.ROOT))) out = com.voidcyan.client.util.NameReplacer.replaceName(out, pair[0], pair[1]);
      }
      PEER_NICK_CACHE.put(text, out);
      return out;
   }

   /** Peer Nick name/nick pairs for chat: the list, or (Everyone) every other player online. Longest names first. */
   public static java.util.List<String[]> peerNickPairs() {
      java.util.List<String[]> out = new java.util.ArrayList<>();
      if (!isPeerNickEnabled) return out;
      if (peerNickMode == 1) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (peerNickEveryone.isBlank() || mc.getNetworkHandler() == null) return out;
         String self = mc.player != null ? mc.player.getGameProfile().name() : "";
         for (net.minecraft.client.network.PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
            String n = e.getProfile().name();
            // Real player names only: custom tab layouts add made-up entries (blank rows, headers) with odd names
            if (n != null && n.matches("[A-Za-z0-9_]{3,16}") && !n.equalsIgnoreCase(self)) out.add(new String[]{n, peerNickEveryone.trim()});
         }
      } else {
         for (String pair : peerNicknames.split(",")) {
            int i = pair.indexOf('=');
            if (i > 0 && i < pair.length() - 1) out.add(new String[]{pair.substring(0, i).trim(), pair.substring(i + 1).trim()});
         }
      }
      out.sort((a, b) -> b[0].length() - a[0].length());
      return out;
   }

   public static boolean isSenderInRange(String name) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || client.world == null || name == null) return true;
      if (name.equalsIgnoreCase(client.player.getGameProfile().name()) || name.equals(client.player.getName().getString())) return true;
      double r = chatRangeFilterDistance;
      for (PlayerEntity p : client.world.getPlayers()) {
         if (p.getGameProfile().name().equalsIgnoreCase(name) || p.getName().getString().equals(name)) {
            return p.squaredDistanceTo(client.player) <= r * r;
         }
      }

      if (client.getNetworkHandler() != null) {
         for (net.minecraft.client.network.PlayerListEntry e : client.getNetworkHandler().getPlayerList()) {
            if (name.equalsIgnoreCase(e.getProfile().name())) return false;
         }
      }

      return true;
   }

   public static String filterHarmfulPlain(String s) {
      if (!isChatModuleEnabled || !isHarmfulWordFilterEnabled || s == null || s.isEmpty() || harmfulWordsList.isEmpty()) return s;
      String lower = s.toLowerCase();
      for (String w : harmfulWordsList.split(",")) {
         String t = w.trim().toLowerCase();
         if (!t.isEmpty() && lower.contains(t)) return "[Content Blocked - Harmful]";
      }

      return s;
   }

   private static List<String> friendPatternSource = List.of();
   private static Pattern[] friendPatterns = new Pattern[0];

   /** True if any friend name appears as a whole word in {@code text}; patterns are rebuilt only when the friend list changes. */
   public static boolean mentionsFriend(String text) {
      if (!friends.equals(friendPatternSource)) {
         friendPatternSource = new ArrayList<>(friends);
         friendPatterns = friendPatternSource.stream().map(f -> Pattern.compile(".*\\b" + Pattern.quote(f) + "\\b.*")).toArray(Pattern[]::new);
      }
      for (Pattern pattern : friendPatterns) {
         if (pattern.matcher(text).matches()) {
            return true;
         }
      }
      return false;
   }

   public void onInitializeClient() {
      loadConfig();
      CritEffectsManager.reload();
      AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
         CritEffectsManager.onAttack(player, world, entity);
         com.voidcyan.client.module.HitParticleManager.onAttack(player, world, entity);
         FeatureModules.onAttack(player, world, entity);
         if (player == MinecraftClient.getInstance().player) com.voidcyan.client.more.MoreModules.onAttack(entity);
         return net.minecraft.util.ActionResult.PASS;
      });
      FeatureModules.initEvents();
      com.voidcyan.client.module.ActionDelay.init();
      com.voidcyan.client.module.SessionRecap.init();
      com.voidcyan.client.module.PersistentChunks.init();
      com.voidcyan.client.module.RobbedCheck.init();
      ClientTickEvents.END_CLIENT_TICK.register(com.voidcyan.client.module.ChatPeek::tick);
      ClientTickEvents.END_CLIENT_TICK.register(com.voidcyan.client.module.ThreeDUi::tick);
      ClientTickEvents.END_CLIENT_TICK.register(com.voidcyan.client.module.FakePlayers::tick);
      ClientTickEvents.END_CLIENT_TICK.register(com.voidcyan.client.cosmetic.Emotes::tick);
      ClientTickEvents.END_CLIENT_TICK.register(client -> FeatureModules.tick(client));
      ClientTickEvents.END_CLIENT_TICK.register(com.voidcyan.client.more.MoreModules::tick);
      ClientTickEvents.END_CLIENT_TICK.register(com.voidcyan.client.module.ShieldTweaks::tick);
      ClientTickEvents.END_CLIENT_TICK.register(com.voidcyan.client.module.DeathInfoManager::tick);
      // World map: records explored chunks per server and dimension, opened with its key (M)
      com.voidcyan.client.module.WorldMap.init();
      com.voidcyan.client.module.NowPlaying.init();
      WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, outline) -> !FeatureWorld.overlayActive());
      // World Environment draws after the translucent terrain: drawn before it, the soft edges of pieces over water
      // would hide the water behind them and show the sand under it.
      WorldRenderEvents.END_MAIN.register(com.voidcyan.client.module.WorldEnvironment::render);
      WorldRenderEvents.END_MAIN.register(ctx -> MotionBlurRenderer.capture());
      WorldRenderEvents.START_MAIN.register(ctx -> com.voidcyan.client.module.PlayerShaderFill.setInWorld(true));
      WorldRenderEvents.END_MAIN.register(ctx -> com.voidcyan.client.module.PlayerShaderFill.setInWorld(false));
      FriendManager.init();
      LogoutSpotsManager.init();
      NoteManager.loadNotes();
      StreakManager.init();
      com.voidcyan.client.module.KillTracker.init();
      com.voidcyan.client.module.KillFeed.init();
      ClientTickEvents.END_CLIENT_TICK.register(client -> com.voidcyan.client.module.KillTracker.tick());
      ClientTickEvents.END_CLIENT_TICK.register(client -> com.voidcyan.client.cosmetic.DemonAura.tick());
      ClientTickEvents.END_CLIENT_TICK.register(client -> com.voidcyan.client.cosmetic.Transform.tick());
      ClientTickEvents.END_CLIENT_TICK.register(client -> com.voidcyan.client.cosmetic.CosmeticSync.tick());
      ClientTickEvents.END_CLIENT_TICK.register(client -> com.voidcyan.client.cosmetic.CosmeticRelay.tick());
      ClientTickEvents.END_CLIENT_TICK.register(FriendManager::tick);
      ClientTickEvents.END_CLIENT_TICK.register(client -> com.voidcyan.client.module.Drugs.tick());
      // Dev-only screenshot test of the settings screens (needs a voidcyan-uitest file in the game folder)
      com.voidcyan.client.screen.UiShotTest.init();
      // Dev-only FPS benchmark (needs a voidcyan-perftest file in the game folder)
      com.voidcyan.client.screen.PerfTest.init();
      // Built-in FPS benchmark (Optimize tab, /benchmark)
      com.voidcyan.client.module.Benchmark.init();
      // Chess over the relay: /chess opens the board, /chess <name> challenges someone
      com.voidcyan.client.chess.ChessNet.init();
      ClientTickEvents.END_CLIENT_TICK.register(client -> com.voidcyan.client.chess.ChessNet.tick());
      net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
         var lit = (java.util.function.Function<String, com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>>)
            net.fabricmc.fabric.api.client.command.v2.ClientCommandManager::literal;
         var word = com.mojang.brigadier.arguments.StringArgumentType.word();
         Runnable open = () -> MinecraftClient.getInstance().send(() -> MinecraftClient.getInstance().setScreen(new com.voidcyan.client.screen.ChessScreen(null)));
         // [+ Add] on a waypoint shared in chat runs this
         dispatcher.register(lit.apply("vcwaypoint").then(lit.apply("add").then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager
            .argument("waypoint", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx -> {
               ctx.getSource().sendFeedback(com.voidcyan.client.module.WaypointShare.add(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "waypoint")));
               return 1;
            }))));
         // /vcfriend: friend requests and messages ([Accept] on a request in chat runs these). Not /friend, so a
         // server's own /friend command keeps working.
         {
            var arg = (java.util.function.Function<String, com.mojang.brigadier.builder.RequiredArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource, String>>)
               n -> net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument(n, word);
            java.util.function.BiFunction<String, java.util.function.Function<String, String>, com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>> named =
               (sub, run) -> lit.apply(sub).then(arg.apply("name").executes(ctx -> {
                  String n = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name");
                  MinecraftClient.getInstance().send(() -> {
                     String out = run.apply(n);
                     if (out != null) ctx.getSource().sendFeedback(net.minecraft.text.Text.literal("[Friends] " + out));
                  });
                  return 1;
               }));
            Runnable openFriends = () -> MinecraftClient.getInstance().send(() -> {
               com.voidcyan.client.screen.ClickGuiScreen.startTab = 4;
               MinecraftClient.getInstance().setScreen(new com.voidcyan.client.screen.ClickGuiScreen(null));
            });
            dispatcher.register(lit.apply("vcfriend")
               .executes(ctx -> {
                  openFriends.run();
                  return 1;
               })
               .then(named.apply("add", FriendManager::request))
               .then(named.apply("accept", n -> {
                  if (FriendManager.incomingFrom(n) == null) return "No friend request from " + n;
                  FriendManager.accept(n);
                  return null;
               }))
               .then(named.apply("decline", n -> {
                  if (FriendManager.incomingFrom(n) == null) return "No friend request from " + n;
                  FriendManager.decline(n);
                  return "Declined " + n + "'s request";
               }))
               .then(named.apply("remove", n -> {
                  if (!FriendManager.isFriend(n)) return n + " isn't your friend";
                  FriendManager.remove(n);
                  return "Removed " + n;
               }))
               .then(lit.apply("msg").then(arg.apply("name").then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager
                  .argument("text", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx -> {
                     String n = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name");
                     String t = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "text");
                     MinecraftClient.getInstance().send(() -> {
                        String real = FriendManager.friendName(n);
                        String err = FriendManager.message(real != null ? real : n, t);
                        ctx.getSource().sendFeedback(err != null ? net.minecraft.text.Text.literal("[Friends] " + err)
                           : net.minecraft.text.Text.literal("✉ To " + (real != null ? real : n) + ": ").formatted(net.minecraft.util.Formatting.AQUA)
                              .append(net.minecraft.text.Text.literal(t).formatted(net.minecraft.util.Formatting.GRAY)));
                     });
                     return 1;
                  }))))
               .then(lit.apply("list").executes(ctx -> {
                  MinecraftClient.getInstance().send(() -> {
                     StringBuilder b = new StringBuilder("[Friends] " + FriendManager.onlineCount() + "/" + FriendManager.friends.size() + " online: ");
                     for (int i = 0; i < FriendManager.friends.size(); i++) {
                        String f = FriendManager.friends.get(i);
                        b.append(i == 0 ? "" : ", ").append(f).append(switch (FriendManager.status(f)) {
                           case IN_SERVER -> " (here)";
                           case ONLINE -> " (online)";
                           case OFFLINE -> "";
                        });
                     }
                     ctx.getSource().sendFeedback(net.minecraft.text.Text.literal(b.toString()));
                  });
                  return 1;
               })));
         }
         // /fakeplayer (or /fake player): client-side dummies to test cosmetics, indicators, hit effects on
         java.util.function.UnaryOperator<com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>> fake = b -> {
            java.util.function.BiFunction<String, java.util.function.Supplier<net.minecraft.text.Text>, com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>> sub =
               (name, run) -> lit.apply(name).executes(ctx -> {
                  ctx.getSource().sendFeedback(run.get());
                  return 1;
               });
            return b.executes(ctx -> {
                  ctx.getSource().sendFeedback(com.voidcyan.client.module.FakePlayers.spawn(null));
                  return 1;
               })
               .then(sub.apply("spawn", () -> com.voidcyan.client.module.FakePlayers.spawn(null))
                  .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("name", word).executes(ctx -> {
                     ctx.getSource().sendFeedback(com.voidcyan.client.module.FakePlayers.spawn(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name")));
                     return 1;
                  })))
               .then(sub.apply("remove", com.voidcyan.client.module.FakePlayers::remove))
               .then(sub.apply("clear", com.voidcyan.client.module.FakePlayers::clear))
               .then(sub.apply("move", com.voidcyan.client.module.FakePlayers::toggleMove))
               .then(sub.apply("sneak", com.voidcyan.client.module.FakePlayers::toggleSneak))
               .then(sub.apply("gear", com.voidcyan.client.module.FakePlayers::copyGear))
               .then(sub.apply("skin", com.voidcyan.client.module.FakePlayers::toggleSkin))
               .then(sub.apply("cosmetics", com.voidcyan.client.module.FakePlayers::toggleCosmetics))
               .then(sub.apply("help", com.voidcyan.client.module.FakePlayers::help));
         };
         dispatcher.register(fake.apply(lit.apply("fakeplayer")));
         dispatcher.register(lit.apply("fake").then(fake.apply(lit.apply("player"))));
         // /emote opens the emote menu, /emote <number or name> plays one, /emote stop ends it
         dispatcher.register(lit.apply("emote")
            .executes(ctx -> {
               MinecraftClient.getInstance().send(() -> MinecraftClient.getInstance().setScreen(new com.voidcyan.client.screen.EmoteScreen()));
               return 1;
            })
            .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("name", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx -> {
               String err = com.voidcyan.client.cosmetic.Emotes.playByName(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"));
               if (err != null) ctx.getSource().sendFeedback(net.minecraft.text.Text.literal("[Emote] " + err));
               return 1;
            })));
         // /benchmark runs the FPS benchmark, /benchmark results shows past runs
         dispatcher.register(lit.apply("benchmark")
            .executes(ctx -> {
               MinecraftClient.getInstance().send(() -> {
                  String err = com.voidcyan.client.module.Benchmark.start();
                  if (err != null) ctx.getSource().sendFeedback(net.minecraft.text.Text.literal("[Benchmark] " + err));
                  else System.out.println("[Benchmark] Starting: leaving for the test world, " + com.voidcyan.client.module.Benchmark.SCENES.length + " scenes");
               });
               return 1;
            })
            .then(lit.apply("results").executes(ctx -> {
               MinecraftClient.getInstance().send(() -> MinecraftClient.getInstance().setScreen(new com.voidcyan.client.screen.BenchmarkScreen(null)));
               return 1;
            })));
         dispatcher.register(lit.apply("beedash").executes(ctx -> {
            MinecraftClient.getInstance().send(() -> MinecraftClient.getInstance().setScreen(new com.voidcyan.client.screen.BeeDashScreen(null)));
            return 1;
         }));
         dispatcher.register(lit.apply("chess")
            .executes(ctx -> {
               open.run();
               return 1;
            })
            .then(lit.apply("accept").then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("name", word).executes(ctx -> {
               var inv = com.voidcyan.client.chess.ChessNet.findInvite(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"));
               if (inv != null) com.voidcyan.client.chess.ChessNet.accept(inv);
               else ctx.getSource().sendFeedback(net.minecraft.text.Text.literal("No chess challenge from that player (it may have expired)"));
               open.run();
               return 1;
            })))
            .then(lit.apply("decline").then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("name", word).executes(ctx -> {
               var inv = com.voidcyan.client.chess.ChessNet.findInvite(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"));
               if (inv != null) com.voidcyan.client.chess.ChessNet.decline(inv);
               return 1;
            })))
            .then(lit.apply("local").executes(ctx -> {
               com.voidcyan.client.chess.ChessNet.startLocal(0);
               open.run();
               return 1;
            }))
            .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("name", word).executes(ctx -> {
               com.voidcyan.client.chess.ChessNet.invite(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), 0, 3);
               ctx.getSource().sendFeedback(net.minecraft.text.Text.literal(com.voidcyan.client.chess.ChessNet.status));
               open.run();
               return 1;
            })));
      });
      // Hats, horns, halo, tail and wings ride on the player model (third person, the wardrobe stage, other VoidCyan players)
      net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
         if (renderer instanceof net.minecraft.client.render.entity.PlayerEntityRenderer<?> pr) {
            @SuppressWarnings({"unchecked", "rawtypes"})
            net.minecraft.client.render.entity.feature.FeatureRendererContext<net.minecraft.client.render.entity.state.PlayerEntityRenderState, net.minecraft.client.render.entity.model.PlayerEntityModel> fc = (net.minecraft.client.render.entity.feature.FeatureRendererContext)pr;
            helper.register(new com.voidcyan.client.cosmetic.CosmeticFeatureRenderer(fc));
            helper.register(new ChinaHatRenderer(fc));
            helper.register(new com.voidcyan.client.module.PlayerShaderFill.Feature(fc));
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(client -> OptimizeManager.tick());
      ClientLifecycleEvents.CLIENT_STARTED.register((ClientStarted)client -> {
         updateMainBackground();
         if (isCustomF3Enabled) {
            CustomF3Manager.syncAllToVanillaProfile(client);
         }
      });
      SoundEvent armorWarningSound = SoundEvent.of(Identifier.of("voidcyan", "armor_warning"));
      Registry.register(Registries.SOUND_EVENT, Identifier.of("voidcyan", "armor_warning"), armorWarningSound);
      ClientPlayConnectionEvents.JOIN.register((Join)(handler, sender, client) -> {
         sessionKills = 0;
         sessionDeaths = 0;
         sessionCrystalDeaths = 0;
         sessionPops = 0;
         sessionCrystalKills = 0;
         sessionAnchorKills = 0;
         sessionClicks = 0;
         sessionHits = 0;
         sessionDamage = 0.0;
         sessionBlocksBroken = 0;
         sessionBlocksPlaced = 0;
         sessionCrystalsPlaced = 0;
         sessionCrystalsBroken = 0;
         sessionAnchorsPlaced = 0;
         sessionAnchorsBlown = 0;
         sessionAnchorsCharged = 0;
         sessionPlayTimeTicks = 0L;
         entityHealthMap.clear();
         WaypointManager.onServerJoin(client, handler);
         if (isCustomF3Enabled) {
            CustomF3Manager.syncAllToVanillaProfile(client);
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> {
         WaypointManager.onServerDisconnect();
         OptimizeManager.onLeaveWorld();
         StreakManager.onSessionEnd();
         TargetHudRenderer.resetItemTracker();
         entityHealthMap.clear();
      });
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> {
         com.voidcyan.client.cosmetic.CosmeticRelay.shutdown();
         WaypointManager.saveWaypoints();
         NoteManager.saveNotes();
         StreakManager.onSessionEnd();
         saveConfig();
      });
      WorldRenderEvents.AFTER_ENTITIES.register((AfterEntities)context -> {
         com.voidcyan.client.module.CustomSky.render(context);
         com.voidcyan.client.module.NowPlaying.renderSky(context);
         com.voidcyan.client.module.Drugs.render(context);
         com.voidcyan.client.module.KillEffects.render(context);
         com.voidcyan.client.module.FlowerField.render(context);
         if (isDamageHeartsEnabled) {
            HeartRenderer.renderAll3D(context);
         }

         if (isHealthIndicatorsEnabled) {
            HealthBarRenderer.renderAll3D(context);
            HealthHeartsRenderer.renderAll3D(context);
         }

         if (attackIndicatorEnabled) {
            AttackIndicator.renderTarget(context);
         }

         if (isCustomHitboxEnabled) {
            HitboxRenderer.renderAll(context);
         }

         if (isChatModuleEnabled && isChatBubblesEnabled) {
            ChatBubbleRenderer.renderAll3D(context);
         }

         // Crit FX models + billboard sparks render whenever the module is on.
         if (CritEffectsManager.enabled) {
            CritModelRenderer.render(context);
            CritBillboardFX.render(context);
         } else if (com.voidcyan.client.module.WorldEnvironment.drawsBolts()) {
            // World Environment lightning (Lightning and Storm) uses the same spark renderer.
            CritBillboardFX.render(context);
         }

         FeatureWorld.render(context);
         com.voidcyan.client.more.MoreModules.renderWorld(context);
         com.voidcyan.client.module.LightLevelOverlay.render(context);

         if (isWaypointsEnabled) {
            WaypointRenderer.renderAll3D(context);
         }

         if (isTotemTraceEnabled) {
            TotemTraceManager.renderAll3D(context);
         }

         if (isPlayerTrailEnabled) {
            PlayerTrailManager.updateTrails();
            PlayerTrailManager.renderTrails(context);
         }


         if (isPlayerEffectEnabled) {
            com.voidcyan.client.module.PlayerEffectRenderer.renderAll(context);
         }

         com.voidcyan.client.cosmetic.CosmeticRenderer.render(context);
         com.voidcyan.client.cosmetic.ForceAura.render(context);

         if (isLogoutSpotsEnabled) {
            LogoutSpotsManager.renderAll(context);
         }

         if ((isHitColorEnabled || isDamageColorEnabled || isTotemPopColorEnabled) && context.consumers() != null) {
            MinecraftClient mcClient = MinecraftClient.getInstance();
            if (mcClient.world != null) {
               VertexConsumer vc = context.consumers().getBuffer(RenderLayers.linesTranslucent());
               Vec3d camPos = mcClient.gameRenderer.getCamera().getCameraPos();
               long now = System.currentTimeMillis();

               for (Entity entity : mcClient.world.getEntities()) {
                  int eid = entity.getId();
                  int outlineArgb = 0;
                  if (shouldApplyTotemPopColor(eid)) {
                     int a = MathHelper.clamp(totemPopColorAlpha, 0, 255);
                     int r = MathHelper.clamp(totemPopColorRed, 0, 255);
                     int g = MathHelper.clamp(totemPopColorGreen, 0, 255);
                     int b = MathHelper.clamp(totemPopColorBlue, 0, 255);
                     outlineArgb = a << 24 | r << 16 | g << 8 | b;
                  } else if (shouldApplyDamageColor(eid)) {
                     int a = MathHelper.clamp(damageColorAlpha, 0, 255);
                     int r = MathHelper.clamp(damageColorRed, 0, 255);
                     int g = MathHelper.clamp(damageColorGreen, 0, 255);
                     int b = MathHelper.clamp(damageColorBlue, 0, 255);
                     outlineArgb = a << 24 | r << 16 | g << 8 | b;
                  } else if (shouldApplyHitColor(eid)) {
                     int a = MathHelper.clamp(hitColorAlpha, 0, 255);
                     int r = MathHelper.clamp(hitColorRed, 0, 255);
                     int g = MathHelper.clamp(hitColorGreen, 0, 255);
                     int b = MathHelper.clamp(hitColorBlue, 0, 255);
                     outlineArgb = a << 24 | r << 16 | g << 8 | b;
                  }

                  if (outlineArgb != 0) {
                     Box box = entity.getBoundingBox().offset(-camPos.x, -camPos.y, -camPos.z).expand(0.05);
                     VoxelShape shape = VoxelShapes.cuboid(box);
                     VertexRendering.drawOutline(context.matrices(), vc, shape, 0.0, 0.0, 0.0, outlineArgb, 2.5F);
                  }
               }
            }
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         updateHitColorTexture();
         CritBillboardFX.tickSparks(1.0F);
         // Effects module: fire "death" trigger when the local player dies.
         if (client.player != null && client.player.isDead() && !wasLocalPlayerDeadLastTick) {
            CritEffectsManager.onDeath(client);
         }
         wasLocalPlayerDeadLastTick = client.player != null && client.player.isDead();
         if (client.player != null) {
            int currentSlot = client.player.getInventory().getSelectedSlot();
            if (currentSlot != lastSelectedSlot) {
               lastSelectedSlot = currentSlot;
               lastSlotSwapTime = System.currentTimeMillis();
            }
         }

         // Fullbright is handled purely in the lightmap mixin; no status effects are added to the player.
         WaypointManager.tickServerCheck(client);
         TargetHudRenderer.trackNearbyPlayers();
         StreakManager.tick();
         long window = MinecraftClient.getInstance().getWindow().getHandle();
         boolean guiKeyDown = GLFW.glfwGetKey(window, 91) == 1 || (editGuiKey > 0 && GLFW.glfwGetKey(window, editGuiKey) == 1);
         if (guiKeyDown && !guiKeyWasDown) {
            if (client.currentScreen == null) {
               client.setScreen(new EditHudScreen(null));
            } else if (client.currentScreen instanceof EditHudScreen) {
               openMainGui(client, null);
            }
         }

         guiKeyWasDown = guiKeyDown;
         if (client.currentScreen == null) {
            for (Entry<String, Integer> entry : moduleKeybinds.entrySet()) {
               String mod = entry.getKey();
               if (!mod.equals("Zoom") && !mod.equals("FreeLook")) {
                  int key = entry.getValue();
                  if (key != -1) {
                     boolean isDown;
                     if (key >= 0 && key <= 7) {
                        isDown = GLFW.glfwGetMouseButton(window, key) == 1;
                     } else {
                        if (key < 32) {
                           continue;
                        }

                        isDown = GLFW.glfwGetKey(window, key) == 1;
                     }

                     boolean wasDown = moduleKeybindsWasPressed.getOrDefault(entry.getKey(), false);
                     if (isDown && !wasDown) {
                        toggleModule(entry.getKey());
                     }

                     moduleKeybindsWasPressed.put(entry.getKey(), isDown);
                  }
               }
            }
         }

         if (client.currentScreen == null && isComboCounterEnabled && comboResetKeybind > 0) {
            boolean isPressed = keyDown(window, comboResetKeybind);
            if (isPressed && !comboResetKeyWasPressed) {
               currentCombo = 0;
               lastComboHitTime = 0L;
            }

            comboResetKeyWasPressed = isPressed;
         }

         if (client.currentScreen == null && isTargetHudEnabled && targetHudResetKeybind > 0) {
            boolean isPressed = keyDown(window, targetHudResetKeybind);
            if (isPressed && !targetHudResetKeyWasPressed) {
               TargetHudRenderer.resetItemTracker();
            }

            targetHudResetKeyWasPressed = isPressed;
         }

         if (freelookAuto && (client.currentScreen == null || !freelookAutoContainer)) {
            // The container that switched freelook on closed: back to the old camera
            freelookAuto = false;
            freelookActive = false;
            client.options.setPerspective(preFreelookPerspective);
         }

         if (isFreelookEnabled && client.currentScreen == null) {
            if (freelookToggleMode) {
               boolean isPressed = keyDown(window, freelookKey);
               if (isPressed && !freelookKeyWasPressed) {
                  freelookActive = !freelookActive;
                  if (freelookActive && client.player != null) {
                     freelookYaw = client.player.getYaw();
                     freelookPitch = client.player.getPitch();
                     preFreelookPerspective = client.options.getPerspective();
                     client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                  } else {
                     client.options.setPerspective(preFreelookPerspective);
                  }
               }

               freelookKeyWasPressed = isPressed;
            } else {
               boolean isPressed = keyDown(window, freelookKey);
               if (isPressed) {
                  if (!freelookActive && client.player != null) {
                     freelookActive = true;
                     freelookYaw = client.player.getYaw();
                     freelookPitch = client.player.getPitch();
                     preFreelookPerspective = client.options.getPerspective();
                     client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                  }
               } else if (freelookActive) {
                  freelookActive = false;
                  client.options.setPerspective(preFreelookPerspective);
               }
            }
         } else if (isFreelookEnabled && freelookAutoContainer && client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen && client.player != null) {
            // Auto freelook: opening the inventory or a container switches to the freelook camera
            if (!freelookActive) {
               freelookActive = true;
               freelookAuto = true;
               freelookYaw = freelookAutoBaseYaw = client.player.getYaw();
               freelookPitch = freelookAutoBasePitch = client.player.getPitch();
               preFreelookPerspective = client.options.getPerspective();
               client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }
         } else if (freelookActive) {
            freelookActive = false;
            freelookAuto = false;
            client.options.setPerspective(preFreelookPerspective);
         }

         if (isStopwatchEnabled && stopwatchKey > 0 && client.currentScreen == null) {
            boolean stopwatchKeyDown = keyDown(window, stopwatchKey);
            if (stopwatchKeyDown && !stopwatchKeyWasPressed) {
               StopwatchManager.toggleRunning();
            }

            stopwatchKeyWasPressed = stopwatchKeyDown;
         } else {
            stopwatchKeyWasPressed = false;
         }

         if (isZoomEnabled && client.currentScreen == null) {
            boolean zoomKeyDown = keyDown(window, zoomKey);
            if (zoomToggleMode) {
               if (zoomKeyDown && !zoomKeyWasPressed) {
                  zoomActive = !zoomActive;
               }

               zoomKeyWasPressed = zoomKeyDown;
            } else {
               zoomActive = zoomKeyDown;
               zoomKeyWasPressed = false;
            }
         } else {
            zoomActive = false;
            zoomKeyWasPressed = false;
         }

         if (zoomActive != prevZoomActive) {
            showNotification("Zoom: " + (zoomActive ? "ON" : "OFF"));
            prevZoomActive = zoomActive;
         }

         if (freelookActive != prevFreelookActive) {
            showNotification("FreeLook: " + (freelookActive ? "ON" : "OFF"));
            prevFreelookActive = freelookActive;
         }

         if (client.world != null && client.player != null) {
            sessionPlayTimeTicks++;
            allTimePlayTimeTicks++;
         }

         NameProtect.INSTANCE.setEnabled(isNickHiderEnabled);
         if (isNickHiderEnabled && client.world != null && client.player != null) {
            updateNameProtectMappings(client);
         }

         if (isDamageHeartsEnabled) {
            syncDamageHeartsToModule();
            DamageHeartsModule.update();
         }

         saveTicks++;
         if (saveTicks >= 200 && configDirty) {
            saveTicks = 0;
            saveConfig();
         }

         if (isTpsDisplayEnabled) {
            long now = System.currentTimeMillis();
            if (lastTickTime > 0L) {
               long interval = now - lastTickTime;
               tickIntervals.addLast(interval);
               if (tickIntervals.size() > 20) {
                  tickIntervals.removeFirst();
               }

               long total = 0L;

               for (long t : tickIntervals) {
                  total += t;
               }

               double avgInterval = (double)total / tickIntervals.size();
               currentTps = Math.min(20.0, 1000.0 / avgInterval);
            }

            lastTickTime = now;
         }
      });
      ClientTickEvents.END_WORLD_TICK.register((EndWorldTick)world -> {
         MinecraftClient mcClient = MinecraftClient.getInstance();
         if (mcClient != null && mcClient.player != null) {
            long now = System.currentTimeMillis();
            Vec3d currentPos = new Vec3d(mcClient.player.getX(), mcClient.player.getY(), mcClient.player.getZ());
            if (lastTrackerPos != null && now - lastTrackerTime <= 1000L && currentPos.squaredDistanceTo(lastTrackerPos) > 250000.0) {
               TargetHudRenderer.resetItemTracker();
            }

            lastTrackerPos = currentPos;
            lastTrackerTime = now;
         }

         LogoutSpotsManager.tick();

         for (Entity entity : world.getEntities()) {
            if (entity instanceof LivingEntity living) {
               float currentHealth = living.getHealth();
               Float lastHealth = entityHealthMap.get(living);
               if (lastHealth != null && currentHealth < lastHealth) {
                  float damage = lastHealth - currentHealth;
                  if (isDamageHeartsEnabled) {
                     DamageHeartsModule.onEntityDamaged(living, damage, null);
                  }

                  if (living == lastAttackedEntity && System.currentTimeMillis() - lastAttackTime < 1000L) {
                     sessionDamage += damage;
                     allTimeDamage += damage;
                  }
               }

               entityHealthMap.put(living, currentHealth);
            }
         }

         damageCountedThisTick.clear();
      });
      ClientReceiveMessageEvents.MODIFY_GAME.register((ModifyGame)(message, overlay) -> {
         if (NameProtect.INSTANCE.isEnabled() && message != null) {
            Text processed = NameProtect.processText(message);
            if (processed != null) {
               return processed;
            }
         }

         return message;
      });
      // Click Sounds: every mouse press in a menu
      net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) ->
         net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.beforeMouseClick(screen).register((s, click) -> com.voidcyan.client.util.ClickSounds.onScreenClick(s)));
      // Drugs: rainbow / color wash under the hotbar and crosshair
      net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.attachElementBefore(
         net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.MISC_OVERLAYS, Identifier.of("voidcyan", "drugs_overlay"),
         (context, tickCounter) -> com.voidcyan.client.module.Drugs.renderOverlay(context));
      HudRenderCallback.EVENT
         .register(
            (HudRenderCallback)(drawContext, tickCounter) -> {
               MinecraftClient client = MinecraftClient.getInstance();
               if (client.currentScreen == null) {
                  boolean isLeftMouseDown = GLFW.glfwGetMouseButton(client.getWindow().getHandle(), 0) == 1;
                  boolean isRightMouseDown = GLFW.glfwGetMouseButton(client.getWindow().getHandle(), 1) == 1;
                  if (isLeftMouseDown && !wasLeftMouseDown) {
                     recordClick(0);
                  }

                  wasLeftMouseDown = isLeftMouseDown;
                  if (isRightMouseDown && !wasRightMouseDown) {
                     recordClick(1);
                  }

                  wasRightMouseDown = isRightMouseDown;
                  if (isKeystrokesEnabled) {
                     long window = client.getWindow().getHandle();
                     pressedKeys.clear();
                     long now = System.currentTimeMillis();
                     keystrokeTimestamps.removeIf(t -> now - t > 2000L);
                     pressedKeys.clear();
                     int[] allKeys = KEYSTROKE_KEYS;

                     for (int key : allKeys) {
                        if (GLFW.glfwGetKey(window, key) == 1) {
                           pressedKeys.add(key);
                        }
                     }
                  }
               }
            }
         );
      HudRenderCallback.EVENT.register((HudRenderCallback)(context, tickCounter) -> {
         // F1 hides the HUD: ours too
         if (MinecraftClient.getInstance().options.hudHidden) return;
         if (isFpsGraphEnabled) {
            FpsGraphManager.onFrame();
         }

         // the AFK screen is up: it covers the panels too
         if (com.voidcyan.client.more.MoreModules.hudCovered()) return;

         if (isInvHudEnabled) {
            applyScale(context, "Inventory", invHudX, invHudY, invHudScale);
            renderInvHud(context);
            resetScale(context);
         }

         if (isCoordinatesEnabled) {
            applyScale(context, "Coordinates", coordinatesX, coordinatesY, coordinatesScale);
            renderCoordinates(context);
            resetScale(context);
         }

         if (isCpsEnabled) {
            applyScale(context, "CPS", cpsX, cpsY, cpsScale);
            renderCps(context);
            resetScale(context);
         }

         if (isKeystrokesEnabled) {
            applyScale(context, "Keystrokes", keystrokesX, keystrokesY, keystrokesScale);
            renderKeystrokes(context);
            resetScale(context);
         }

         if (isCompassEnabled) {
            applyScale(context, "Compass", compassX, compassY, compassScale);
            renderCompass(context);
            resetScale(context);
         }

         if (isArmorStatusEnabled) {
            applyScale(context, "Armor Status", armorStatusX, armorStatusY, armorStatusScale);
            renderArmorStatus(context);
            resetScale(context);
         }

         FeatureModules.renderHud(context);
         com.voidcyan.client.more.MoreModules.renderHud(context);

         if (isTargetHudEnabled) {
            applyScale(context, "Target HUD", targetHudX, targetHudY, targetHudScale);
            TargetHudRenderer.render(context);
            resetScale(context);

            if (targetHudAboveHead) {
               TargetHudRenderer.renderAboveHead(context);
            }
         }

         if (isTargetHudEnabled && targetHudShowEnemyCrucials) {
            applyScale(context, "Enemy Info", enemyCrucialsHudX, enemyCrucialsHudY, enemyCrucialsHudScale);
            EnemyCrucialsHudRenderer.render(context);
            resetScale(context);
         }

         if (isTargetHudEnabled && targetHudMmoArmorDisplay) {
            applyScale(context, "MMO Armor Display", targetHudMmoArmorX, targetHudMmoArmorY, targetHudMmoArmorScale);
            MmoArmorHudRenderer.render(context);
            resetScale(context);
         }

         if (isStatsHudEnabled) {
            applyScale(context, "Stats HUD", statsHudX, statsHudY, statsHudScale);
            renderStatsHud(context);
            resetScale(context);
         }

         if (isPotionStatusEnabled) {
            applyScale(context, "Potion Status", potionStatusX, potionStatusY, potionStatusScale);
            PotionStatusRenderer.render(context);
            resetScale(context);
         }

         if (isComboCounterEnabled) {
            applyScale(context, "Combo Counter", comboCounterX, comboCounterY, comboCounterScale);
            renderComboCounter(context);
            resetScale(context);
         }

         if (isNotificationsEnabled) {
            applyScale(context, "Notifications", notificationsX, notificationsY, notificationsScale);
            renderNotifications(context);
            resetScale(context);
         }

         if (isItemNotifEnabled || com.voidcyan.client.module.ItemNotifications.hasAlerts()) {
            applyScale(context, "Item Notifications", itemNotifX, itemNotifY, itemNotifScale);
            com.voidcyan.client.module.ItemNotifications.render(context);
            resetScale(context);
         }

         if (isActionDelayEnabled) {
            applyScale(context, "Action Delay", actionDelayX, actionDelayY, actionDelayScale);
            com.voidcyan.client.module.ActionDelay.render(context, MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.EditHudScreen);
            resetScale(context);
         }

         if (isHotbarKeysEnabled) {
            com.voidcyan.client.module.HotbarKeys.render(context);
         }

         if (isHealCounterEnabled) {
            applyScale(context, "Heal Counter", healCounterX, healCounterY, healCounterScale);
            com.voidcyan.client.module.HealCounter.render(context, MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.EditHudScreen);
            resetScale(context);
         }

         if (com.voidcyan.client.module.SuppliesHud.enabled) {
            applyScale(context, "Supplies HUD", com.voidcyan.client.module.SuppliesHud.x, com.voidcyan.client.module.SuppliesHud.y, com.voidcyan.client.module.SuppliesHud.scale);
            com.voidcyan.client.module.SuppliesHud.render(context, MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.EditHudScreen);
            resetScale(context);
         }

         if (com.voidcyan.client.module.ElytraHud.enabled) {
            applyScale(context, "Elytra HUD", com.voidcyan.client.module.ElytraHud.x, com.voidcyan.client.module.ElytraHud.y, com.voidcyan.client.module.ElytraHud.scale);
            com.voidcyan.client.module.ElytraHud.render(context, MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.EditHudScreen);
            resetScale(context);
         }

         if (com.voidcyan.client.module.ShieldTimer.enabled) {
            applyScale(context, "Shield Timer", com.voidcyan.client.module.ShieldTimer.x, com.voidcyan.client.module.ShieldTimer.y, com.voidcyan.client.module.ShieldTimer.scale);
            com.voidcyan.client.module.ShieldTimer.render(context, MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.EditHudScreen);
            resetScale(context);
         }

         if (com.voidcyan.client.module.KillFeed.enabled) {
            applyScale(context, "Kill Feed", com.voidcyan.client.module.KillFeed.x, com.voidcyan.client.module.KillFeed.y, com.voidcyan.client.module.KillFeed.scale);
            com.voidcyan.client.module.KillFeed.render(context, MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.EditHudScreen);
            resetScale(context);
         }

         if (com.voidcyan.client.module.KillStreak.enabled) {
            applyScale(context, "Kill Streak", com.voidcyan.client.module.KillStreak.x, com.voidcyan.client.module.KillStreak.y, com.voidcyan.client.module.KillStreak.scale);
            com.voidcyan.client.module.KillStreak.render(context, MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.EditHudScreen);
            resetScale(context);
         }

         if (isGroundDistEnabled) {
            applyScale(context, "Ground Distance", groundDistX, groundDistY, groundDistScale);
            com.voidcyan.client.module.GroundDistance.render(context, MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.EditHudScreen);
            resetScale(context);
         }

         if (isPingDisplayEnabled) {
            applyScale(context, "Ping Display", pingDisplayX, pingDisplayY, pingDisplayScale);
            renderPingDisplay(context);
            resetScale(context);
         }

         if (isLowHealthAlarmEnabled) {
            applyScale(context, "Low Health", lowHealthAlarmX, lowHealthAlarmY, lowHealthAlarmScale);
            LowHealthAlarmManager.render(context);
            resetScale(context);
         }

         if (isPotWarningEnabled) {
            applyScale(context, "Pot Warning", potWarningX, potWarningY, potWarningScale);
            PotWarningManager.render(context);
            resetScale(context);
         }

         if (isDropPreventionEnabled) {
            applyScale(context, dropPreventionX, dropPreventionY, dropPreventionScale);
            DropPreventionManager.render(context);
            resetScale(context);
         }

         if (isServerInfoEnabled) {
            applyScale(context, "Server Info", serverInfoX, serverInfoY, serverInfoScale);
            ServerInfoManager.render(context);
            resetScale(context);
         }

         if (isSpeedDisplayEnabled) {
            applyScale(context, "Speed Display", speedDisplayX, speedDisplayY, speedDisplayScale);
            renderSpeedDisplay(context);
            resetScale(context);
         }

         if (isBiomeDisplayEnabled) {
            applyScale(context, "Biome Display", biomeDisplayX, biomeDisplayY, biomeDisplayScale);
            renderBiomeDisplay(context);
            resetScale(context);
         }

         if (isDonutRegionsEnabled) {
            applyScale(context, "Donut Regions", donutRegionsX, donutRegionsY, donutRegionsScale);
            com.voidcyan.client.module.DonutRegionsHud.render(context);
            resetScale(context);
         }

         if (com.voidcyan.client.module.Minimap.enabled) {
            applyScale(context, com.voidcyan.client.module.Minimap.resolvedX(), com.voidcyan.client.module.Minimap.y, com.voidcyan.client.module.Minimap.scale);
            com.voidcyan.client.module.Minimap.render(context);
            resetScale(context);
         }

         if (com.voidcyan.client.module.NowPlaying.visible()) {
            applyScale(context, "Now Playing", com.voidcyan.client.module.NowPlaying.x, com.voidcyan.client.module.NowPlaying.y, com.voidcyan.client.module.NowPlaying.scale);
            com.voidcyan.client.module.NowPlaying.render(context);
            resetScale(context);
         }

         if (isEntityCounterEnabled) {
            applyScale(context, "Entity Counter", entityCounterX, entityCounterY, entityCounterScale);
            renderEntityCounter(context);
            resetScale(context);
         }

         if (isIrlClockEnabled) {
            applyScale(context, "IRL Clock", irlClockX, irlClockY, irlClockScale);
            renderIrlClock(context);
            resetScale(context);
         }

         if (isTotemCounterEnabled) {
            applyScale(context, "Totem Counter", totemCounterX, totemCounterY, totemCounterScale);
            renderTotemCounter(context);
            resetScale(context);
         }

         if (isArrowCounterEnabled) {
            applyScale(context, "Arrow Counter", arrowCounterX, arrowCounterY, arrowCounterScale);
            renderArrowCounter(context);
            resetScale(context);
         }

         if (isReachDisplayEnabled) {
            applyScale(context, "Reach Display", reachDisplayX, reachDisplayY, reachDisplayScale);
            renderReachDisplay(context);
            resetScale(context);
         }

         if (isPackDisplayEnabled) {
            applyScale(context, packDisplayX, packDisplayY, packDisplayScale);
            renderPackDisplay(context);
            resetScale(context);
         }

         if (isBlockIndicatorEnabled) {
            applyScale(context, blockIndicatorX, blockIndicatorY, blockIndicatorScale);
            renderBlockIndicator(context);
            resetScale(context);
         }

         if (isDeathInfoEnabled && deathInfoShowOnScreen && hasDeathInfo) {
            applyScale(context, "Death Info", deathInfoX, deathInfoY, deathInfoScale);
            renderDeathInfo(context);
            resetScale(context);
         }

         if (isTpsDisplayEnabled) {
            applyScale(context, "TPS Display", tpsDisplayX, tpsDisplayY, tpsDisplayScale);
            renderTpsDisplay(context);
            resetScale(context);
         }

         if (isStopwatchEnabled) {
            applyScale(context, stopwatchX, stopwatchY, stopwatchScale);
            StopwatchManager.render(context);
            resetScale(context);
         }

         // The HUD watermark can be turned off; the one over in-game menus (FeatureModules) always shows.
         if (isWatermarkEnabled) renderWatermark(context);

         if (isKeybindsDisplayEnabled) {
            KeybindsHudRenderer.render(context);
         }

         if (isArrayListEnabled) {
            applyScale(context, "Array List", arrayListX, arrayListY, arrayListScale);
            ArrayListManager.render(context);
            resetScale(context);
         }

         com.voidcyan.client.module.IslandHud.render(context);

         if (isFpsCounterEnabled) {
            applyScale(context, "FPS Counter", fpsCounterX, fpsCounterY, fpsCounterScale);
            renderFpsCounter(context);
            resetScale(context);
         }

         if (isFpsGraphEnabled) {
            applyScale(context, "FPS Graph", fpsGraphX, fpsGraphY, fpsGraphScale);
            FpsGraphManager.render(context);
            resetScale(context);
         }

         if (isTntTimerEnabled) {
            TntTimerRenderer.renderHud(context);
         }

         if (isTextHudEnabled) {
            applyScale(context, "Custom Text", textHudX, textHudY, textHudScale);
            TextHudRenderer.render(context, 0, 0);
            resetScale(context);
         }

         if (isChatHeadsEnabled) {
            applyScale(context, 10, 10, 1.0F);
            renderChatHeads(context);
            resetScale(context);
         }

         if (isMouseStrokesEnabled) {
            applyScale(context, "Mouse Strokes", mouseStrokesX, mouseStrokesY, mouseStrokesScale);
            MouseStrokesRenderer.render(context);
            resetScale(context);
         }

         if (isAttackHudEnabled) {
            applyScale(context, attackHudX, attackHudY, 1.0F);
            AttackHudRenderer.render(context);
            resetScale(context);
         }

         if (isNameTagItemsEnabled) {
            NameTagItemsRenderer.render(context);
         }
      });
   }

   /**
    * HUD parts pinned to spots in the world (waypoint markers, logout spots). Drawn on every real frame outside the
    * HUD FPS Limit cache, so they stay glued to the world while you turn instead of lagging at the HUD frame rate.
    */
   public static void renderLiveHud(DrawContext context) {
      if (MinecraftClient.getInstance().options.hudHidden) return;
      try {
         if (isWaypointsEnabled) WaypointRenderer.renderHud(context);
         if (isLogoutSpotsEnabled) LogoutSpotsManager.renderHud(context);
         if (com.voidcyan.client.module.ShieldTimer.enabled) com.voidcyan.client.module.ShieldTimer.renderWorld(context);
      } catch (Throwable t) {
         // Never let a marker break the frame
      }
   }

   private static final int[] KEYSTROKE_KEYS = {48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78, 79, 80, 81, 82, 83, 84, 85, 86, 87, 88, 89, 90, 32, 256, 257, 258, 259, 340, 344, 341, 345, 342, 346, 280, 45, 61, 91, 93, 92, 59, 39, 44, 46, 47};

   /**
    * HUD FPS Limit: work the HUD callbacks normally do every frame that must keep running on frames where the
    * HUD is replayed instead of drawn (FPS graph samples, CPS click detection).
    */
   public static void onHudFrameSkipped() {
      if (isFpsGraphEnabled) FpsGraphManager.onFrame();
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.currentScreen == null) {
         long window = client.getWindow().getHandle();
         boolean left = GLFW.glfwGetMouseButton(window, 0) == 1;
         boolean right = GLFW.glfwGetMouseButton(window, 1) == 1;
         if (left && !wasLeftMouseDown) recordClick(0);
         wasLeftMouseDown = left;
         if (right && !wasRightMouseDown) recordClick(1);
         wasRightMouseDown = right;
      }
   }

   /** Keyboard key held? Unbound keys (-1, 0) are skipped; polling them makes GLFW log "Invalid key" every frame. */
   private static boolean keyDown(long window, int key) {
      return key >= GLFW.GLFW_KEY_SPACE && GLFW.glfwGetKey(window, key) == 1;
   }

   /** Draws the watermark at its custom (dragged) spot or chosen corner. */
   public static void renderWatermark(DrawContext context) {
      // The Cards and Standard Client GUIs show their own name: the watermark would sit on top of it
      if (MinecraftClient.getInstance().currentScreen instanceof com.voidcyan.client.screen.AltGuiScreen) return;
      if (watermarkCorner == 0) {
         applyScale(context, "Watermark", watermarkX, watermarkY, watermarkScale);
         WatermarkManager.render(context);
         resetScale(context);
      } else {
         WatermarkManager.renderCorner(context, watermarkCorner);
      }
   }

   /** applyScale for an Edit HUD element: its Alignment (HudAlign) shifts it so the chosen side stays put. */
   public static void applyScale(DrawContext context, String element, int x, int y, float scale) {
      applyScale(context, com.voidcyan.client.module.HudAlign.x(element, x, scale), y, scale);
   }

   public static void applyScale(DrawContext context, int x, int y, float scale) {
      MinecraftClient _mc = MinecraftClient.getInstance();
      float k = 1.0F;
      if (_mc != null && _mc.getWindow() != null) {
         // Positions are in the GUI-scale-independent HUD space (see HudScale), not vanilla scaled pixels.
         k = HudScale.k();
         x = Math.max(0, Math.min(x, HudScale.logicalWidth() - 10));
         y = Math.max(0, Math.min(y, HudScale.logicalHeight() - 10));
      }

      context.getMatrices().pushMatrix();
      context.getMatrices().scale(k, k);
      context.getMatrices().translate(x, y);
      context.getMatrices().scale(scale, scale);
   }

   public static void resetScale(DrawContext context) {
      context.getMatrices().popMatrix();
   }

   public static void renderFpsCounter(DrawContext context) {
      if (isFpsCounterEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.currentScreen == null) {
            if (shouldUpdateHudValues()) {
               int fps = FpsGraphManager.currentFps > 0 ? FpsGraphManager.currentFps : client.getCurrentFps();
               cachedFpsText = "FPS: " + fps;
               cachedFps = fps;
            }

            int x = 0;
            int y = 0;
            com.voidcyan.client.module.HudBox.draw(context, "FPS Counter", x, y, x + 80, y + 20);
            // Label on the left, the number on the right; it only turns yellow / red when frames drop
            String v = cachedFps < 0 ? "--" : String.valueOf(cachedFps);
            int col = cachedFps < 0 || cachedFps >= 60 ? com.voidcyan.client.module.HudPaint.text() : cachedFps >= 30 ? 0xFFFFD166 : 0xFFFF6B6B;
            boolean solid = com.voidcyan.client.module.HudBox.solid("FPS Counter");
            com.voidcyan.client.module.HudPaint.text(context, client.textRenderer, "FPS", x + 6, y + 6, com.voidcyan.client.module.HudPaint.muted(), solid);
            com.voidcyan.client.module.HudPaint.text(context, client.textRenderer, v, x + 80 - 6 - client.textRenderer.getWidth(v), y + 6, col, solid);
         }
      }
   }

   public static void renderCoordinates(DrawContext context) {
      if (isCoordinatesEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            if (client.currentScreen == null) {
               if (shouldUpdateHudValues()) {
                  int playerX = (int)client.player.getX();
                  int playerY = (int)client.player.getY();
                  int playerZ = (int)client.player.getZ();
                  String direction = getCardinalDirection(client.player.getYaw());
                  cachedCoordsText = String.format("XYZ: %d %d %d [%s]", playerX, playerY, playerZ, direction);
                  cachedCoordsParts = new String[]{String.valueOf(playerX), String.valueOf(playerY), String.valueOf(playerZ), direction};
                  cachedCoordsWidth = coordsWidth(client.textRenderer);
               }

               int x = 0;
               int y = 0;
               int tw = cachedCoordsWidth;
               com.voidcyan.client.module.HudBox.draw(context, "Coordinates", x, y, x + tw, y + 20);
               // "X 12  Y 64  Z -30  N": dimmed axis letters, the numbers, the facing in the accent color
               net.minecraft.client.font.TextRenderer tr = client.textRenderer;
               boolean solid = com.voidcyan.client.module.HudBox.solid("Coordinates");
               int cx = x + 6;
               for (int i = 0; i < 3; i++) {
                  String axis = i == 0 ? "X" : i == 1 ? "Y" : "Z";
                  com.voidcyan.client.module.HudPaint.text(context, tr, axis, cx, y + 6, com.voidcyan.client.module.HudPaint.muted(), solid);
                  cx += tr.getWidth(axis) + 3;
                  com.voidcyan.client.module.HudPaint.text(context, tr, cachedCoordsParts[i], cx, y + 6, com.voidcyan.client.module.HudPaint.text(), solid);
                  cx += tr.getWidth(cachedCoordsParts[i]) + 7;
               }
               com.voidcyan.client.module.HudPaint.text(context, tr, cachedCoordsParts[3], cx, y + 6, com.voidcyan.client.module.HudPaint.accent(), solid);
            }
         }
      }
   }

   public static int getCoordinatesHudWidth() {
      return cachedCoordsWidth;
   }

   /** Coordinates panel width: "X 12  Y 64  Z -30  N" with the panel's padding. */
   private static int coordsWidth(net.minecraft.client.font.TextRenderer tr) {
      int w = 6;
      for (int i = 0; i < 3; i++) w += tr.getWidth(i == 0 ? "X" : i == 1 ? "Y" : "Z") + 3 + tr.getWidth(cachedCoordsParts[i]) + 7;
      return w + tr.getWidth(cachedCoordsParts[3]) + 6;
   }

   private static String getCardinalDirection(float yaw) {
      float normalizedYaw = (yaw % 360.0F + 360.0F) % 360.0F;
      if (normalizedYaw >= 337.5 || normalizedYaw < 22.5) {
         return "S";
      } else if (normalizedYaw >= 22.5 && normalizedYaw < 67.5) {
         return "SW";
      } else if (normalizedYaw >= 67.5 && normalizedYaw < 112.5) {
         return "W";
      } else if (normalizedYaw >= 112.5 && normalizedYaw < 157.5) {
         return "NW";
      } else if (normalizedYaw >= 157.5 && normalizedYaw < 202.5) {
         return "N";
      } else if (normalizedYaw >= 202.5 && normalizedYaw < 247.5) {
         return "NE";
      } else {
         return normalizedYaw >= 247.5 && normalizedYaw < 292.5 ? "E" : "SE";
      }
   }

   /** A one-line text HUD: its panel and "Label: value" text with the label dimmed. */
   private static void hudLine(DrawContext context, net.minecraft.client.font.TextRenderer tr, String module, String text, int valueColor) {
      int w = com.voidcyan.client.module.HudBox.textWidth(tr, text) + 12;
      com.voidcyan.client.module.HudBox.draw(context, module, 0, 0, w, 20);
      com.voidcyan.client.module.HudBox.text(context, tr, module, text, 6, 6, valueColor);
   }

   public static void renderCps(DrawContext context) {
      if (isCpsEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.currentScreen == null) {
            int x = 0;
            int y = 0;
            long currentTime = System.currentTimeMillis();
            leftClickTimestamps.removeIf(timestamp -> currentTime - timestamp > 1000L);
            rightClickTimestamps.removeIf(timestamp -> currentTime - timestamp > 1000L);
            int leftCps = leftClickTimestamps.size();
            int rightCps = rightClickTimestamps.size();
            String cpsText = "CPS: " + leftCps + " · " + rightCps;
            int w = Math.max(60, com.voidcyan.client.module.HudBox.textWidth(client.textRenderer, cpsText) + 12);
            com.voidcyan.client.module.HudBox.draw(context, "CPS", x, y, x + w, y + 20);
            com.voidcyan.client.module.HudBox.text(context, client.textRenderer, "CPS", cpsText, x + 6, y + 6, com.voidcyan.client.module.HudPaint.text());
         }
      }
   }

   public static void recordClick(int button) {
      com.voidcyan.client.util.ClickSounds.onGameClick();
      long timestamp = System.currentTimeMillis();
      if (button == 0) {
         leftClickTimestamps.add(timestamp);
         sessionClicks++;
         allTimeClicks++;
      } else if (button == 1) {
         rightClickTimestamps.add(timestamp);
      }
      // Only the last second matters (CPS). Trimmed here too, so the lists can't grow all session while the CPS HUD is off.
      leftClickTimestamps.removeIf(t -> timestamp - t > 1000L);
      rightClickTimestamps.removeIf(t -> timestamp - t > 1000L);
   }

   public static void renderKeystrokes(DrawContext context) {
      if (isKeystrokesEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.currentScreen == null) {
            KeystrokesModes.render(context, keystrokesMode);
         }
      }
   }

   public static void renderInvHud(DrawContext context) {
      if (isInvHudEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            if (client.currentScreen == null) {
               int startX = 0;
               int pad = invHudShowBorders ? 3 : 0;
               int startY = pad;
               int borderThickness = invHudBorderThickness;
               int borderColor = getPrimaryColor();
               int bgWidth = 176;
               int mainInvHeight = 58;
               int hotbarHeight = 22;
               int totalHeight = invHudShowHotbar ? mainInvHeight + hotbarHeight + 4 : mainInvHeight;
               if (!invHudTransparent) {
                  if (invHudShowBorders) {
                     context.drawTexture(
                        RenderPipelines.GUI_TEXTURED, InventoryScreen.BACKGROUND_TEXTURE, startX, startY, 0.0F, 84.0F, bgWidth, mainInvHeight, 256, 256
                     );
                  } else {
                     context.drawTexture(
                        RenderPipelines.GUI_TEXTURED, InventoryScreen.BACKGROUND_TEXTURE, startX + 7, startY, 7.0F, 84.0F, 162, mainInvHeight, 256, 256
                     );
                  }
                  if (invHudShowHotbar) {
                     int hotbarScreenY = startY + mainInvHeight + 4;
                     if (invHudShowBorders) {
                        context.drawTexture(
                           RenderPipelines.GUI_TEXTURED, InventoryScreen.BACKGROUND_TEXTURE, startX, hotbarScreenY, 0.0F, 142.0F, bgWidth, hotbarHeight, 256, 256
                        );
                     } else {
                        context.drawTexture(
                           RenderPipelines.GUI_TEXTURED, InventoryScreen.BACKGROUND_TEXTURE, startX + 7, hotbarScreenY + 7, 7.0F, 149.0F, 162, 18, 256, 256
                        );
                     }
                  }

                  int bTop = startY - pad;
                  int bH = totalHeight + pad * 2;
                  for (int i = 0; i < (invHudShowBorders ? borderThickness : 0); i++) {
                     context.fill(startX - i, bTop - i, startX + bgWidth + i, bTop - i + 1, borderColor);
                     context.fill(startX - i, bTop + bH + i - 1, startX + bgWidth + i, bTop + bH + i, borderColor);
                     context.fill(startX - i, bTop - i, startX - i + 1, bTop + bH + i, borderColor);
                     context.fill(startX + bgWidth + i - 1, bTop - i, startX + bgWidth + i, bTop + bH + i, borderColor);
                  }

                  if (invHudGlow) {
                     drawBorderGlow(context, startX - (invHudShowBorders ? borderThickness - 1 : 0), bTop - (invHudShowBorders ? borderThickness - 1 : 0),
                        bgWidth + (invHudShowBorders ? (borderThickness - 1) * 2 : 0), bH + (invHudShowBorders ? (borderThickness - 1) * 2 : 0), borderColor);
                  }
               }

               int slotSize = 18;
               int mainInvX = startX + 8;
               int mainInvY = startY;

               for (int row = 0; row < 3; row++) {
                  for (int col = 0; col < 9; col++) {
                     int index = 9 + row * 9 + col;
                     ItemStack stack = client.player.getInventory().getStack(index);
                     int x = mainInvX + col * slotSize;
                     int y = mainInvY + row * slotSize;
                     context.drawItem(stack, x, y);
                     if (invHudShowItemCount) {
                        context.drawStackOverlay(client.textRenderer, stack, x, y);
                     }
                  }
               }

               if (invHudShowHotbar) {
                  int hotbarScreenY = startY + mainInvHeight + 4;

                  for (int colx = 0; colx < 9; colx++) {
                     ItemStack stack = client.player.getInventory().getStack(colx);
                     int x = mainInvX + colx * slotSize;
                     int y = hotbarScreenY + 8;
                     context.drawItem(stack, x, y);
                     if (invHudShowItemCount) {
                        context.drawStackOverlay(client.textRenderer, stack, x, y);
                     }
                  }
               }
            }
         }
      }
   }

   public static void renderCompass(DrawContext context) {
      if (isCompassEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            if (client.currentScreen == null) {
               int x = 0;
               int y = 0;
               float yaw = client.player.getYaw();
               float normalizedYaw = (yaw % 360.0F + 360.0F) % 360.0F;
               int barWidth = 200;
               int barHeight = 30;
               int centerX = x + barWidth / 2;
               com.voidcyan.client.module.HudBox.draw(context, "Compass", x, y, x + barWidth, y + barHeight);
               int pixelsPerDegree = 2;
               int visibleDegrees = barWidth / pixelsPerDegree;
               int halfVisible = visibleDegrees / 2;

               for (int deg = -halfVisible; deg <= halfVisible; deg++) {
                  int screenDeg = (int)((normalizedYaw + deg + 360.0F) % 360.0F);
                  int drawX = centerX + deg * pixelsPerDegree;
                  if (drawX >= x + 5 && drawX <= x + barWidth - 5 && screenDeg % 15 == 0) {
                     int tickHeight = screenDeg % 45 == 0 ? 10 : 5;
                     context.fill(drawX, y + barHeight - tickHeight - 5, drawX + 1, y + barHeight - 5, -1);
                     if (screenDeg % 45 == 0) {
                        String label = getCompassLabel(screenDeg);
                        int textWidth = client.textRenderer.getWidth(label);
                        context.drawTextWithShadow(client.textRenderer, label, drawX - textWidth / 2, y + 3, -1);
                     }

                     if (screenDeg % 15 == 0 && screenDeg % 45 != 0) {
                        String degText = String.valueOf(screenDeg);
                        int textWidth = client.textRenderer.getWidth(degText);
                        if (textWidth < 20) {
                           context.drawText(client.textRenderer, degText, drawX - textWidth / 2, y + barHeight - 14, -1431655766, false);
                        }
                     }
                  }
               }

               int indicatorY = y + barHeight - 5;
               context.fill(centerX, indicatorY - 8, centerX + 1, indicatorY, getPrimaryColor());
               context.fill(centerX - 3, indicatorY - 5, centerX, indicatorY - 8, getPrimaryColor());
               context.fill(centerX + 1, indicatorY - 5, centerX + 4, indicatorY - 8, getPrimaryColor());
               String yawText = String.format("%.1f", normalizedYaw);
               int yawTextWidth = client.textRenderer.getWidth(yawText);
               context.drawTextWithShadow(client.textRenderer, yawText, centerX - yawTextWidth / 2, y + barHeight + 2, getPrimaryColor());
            }
         }
      }
   }

   private static String getCompassLabel(int degrees) {
      switch (degrees) {
         case 0:
            return "S";
         case 45:
            return "SW";
         case 90:
            return "W";
         case 135:
            return "NW";
         case 180:
            return "N";
         case 225:
            return "NE";
         case 270:
            return "E";
         case 315:
            return "SE";
         default:
            return "";
      }
   }

   public static void renderArmorStatus(DrawContext context) {
      if (isArmorStatusEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            if (client.currentScreen == null) {
               int x = 0;
               int y = 0;
               int[] armorSlots = new int[]{3, 2, 1, 0};
               String[] var10000 = new String[]{"Helmet", "Chest", "Legs", "Boots"};
               int itemSize = 20;
               int gap = 2;
               int bgWidth;
               int bgHeight;
               // Vanilla: hotbar slots, sharing their borders like the hotbar
               boolean van = armorStatusVanillaSlots;
               int step = van ? 21 : itemSize + gap;
               int slotW = step;
               if (armorStatusOrientation == 1) {
                  for (int slot : armorSlots) {
                     ItemStack st = client.player.getEquippedStack(switch (slot) {
                        case 1 -> EquipmentSlot.LEGS;
                        case 2 -> EquipmentSlot.CHEST;
                        case 3 -> EquipmentSlot.HEAD;
                        default -> EquipmentSlot.FEET;
                     });
                     if (!st.isEmpty() && st.isDamageable()) {
                        int max = st.getMaxDamage();
                        int cur = max - st.getDamage();
                        String t = armorStatusDisplayMode == 0
                           ? cur * 100 / max + "%"
                           : armorStatusDisplayMode == 1 ? cur + "/" + max : cur * 100 / max + "% (" + cur + "/" + max + ")";
                        slotW = Math.max(slotW, (int)(client.textRenderer.getWidth(t) * 0.6F) + gap * 2);
                     }
                  }

                  bgWidth = slotW * 4 + gap * 2 + 5;
                  bgHeight = itemSize + gap * 2 + 5;
               } else {
                  bgWidth = 100;
                  bgHeight = van ? 21 * 4 + 4 : itemSize * 4 + gap * 5 + 5;
               }

               if (!com.voidcyan.client.module.HudBox.style("Armor Status").transparent) {
                  if (armorStatusGlow) drawBorderGlow(context, x, y, bgWidth, bgHeight, getPrimaryColor());
                  com.voidcyan.client.module.HudBox.draw(context, "Armor Status", x, y, x + bgWidth, y + bgHeight);
               }

               for (int i = 0; i < 4; i++) {
                  int slot = armorSlots[i];

                  ItemStack stack = client.player.getEquippedStack(switch (slot) {
                     case 1 -> EquipmentSlot.LEGS;
                     case 2 -> EquipmentSlot.CHEST;
                     case 3 -> EquipmentSlot.HEAD;
                     default -> EquipmentSlot.FEET;
                  });
                  int itemX;
                  int itemY;
                  if (armorStatusOrientation == 1) {
                     itemX = x + gap + i * slotW + (slotW - (van ? 16 : itemSize)) / 2;
                     itemY = y + gap;
                  } else {
                     itemX = x + 5;
                     itemY = van ? y + 2 + i * step : y + gap + i * step;
                  }

                  if (!stack.isEmpty() || armorStatusShowEmptySlots) {
                     if (armorStatusVanillaSlots) {
                        // A hotbar slot: the hotbar's first slot (with its left edge) and its right end, 22x22
                        int cx = itemX - 3, cy = itemY - 1;
                        context.drawGuiTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla("hud/hotbar"), 182, 22, 0, 0, cx, cy, 21, 22);
                        context.drawGuiTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla("hud/hotbar"), 182, 22, 181, 0, cx + 21, cy, 1, 22);
                     }
                     if (!stack.isEmpty()) {
                        context.drawItem(stack, itemX, itemY + 2);
                        context.drawStackOverlay(client.textRenderer, stack, itemX, itemY + 2);
                     } else {
                        // Show Empty Slots: the inventory's faded armor outline, and a dash where the durability goes
                        String sprite = switch (slot) {
                           case 3 -> "container/slot/helmet";
                           case 2 -> "container/slot/chestplate";
                           case 1 -> "container/slot/leggings";
                           default -> "container/slot/boots";
                        };
                        if (armorStatusVanillaSlots) {
                           // Just the armor outline in the slot, light so it shows on the dark hotbar
                           context.drawGuiTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla(sprite), itemX, itemY + 2, 16, 16, 0xB0FFFFFF);
                        } else {
                        context.fill(itemX - 1, itemY + 1, itemX + 17, itemY + 19, 0x40000000);
                        context.drawGuiTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, Identifier.ofVanilla(sprite), itemX, itemY + 2, 16, 16, 0x90FFFFFF);
                        if (armorStatusOrientation == 1) {
                           context.getMatrices().pushMatrix();
                           context.getMatrices().translate(itemX + (itemSize - client.textRenderer.getWidth("-") * 0.6F) / 2.0F, itemY - 8);
                           context.getMatrices().scale(0.6F, 0.6F);
                           context.drawTextWithShadow(client.textRenderer, "-", 0, 0, 0xFF808080);
                           context.getMatrices().popMatrix();
                        } else {
                           context.drawTextWithShadow(client.textRenderer, "-", x + 28, itemY + 6, 0xFF808080);
                        }
                        }
                     }

                     if (!stack.isEmpty() && stack.isDamageable()) {
                        int maxDurability = stack.getMaxDamage();
                        int currentDurability = maxDurability - stack.getDamage();
                        int percent = currentDurability * 100 / maxDurability;
                        if (armorStatusWarningSound && percent <= armorStatusWarningThreshold && percent > 0) {
                           if (percent < lastDurability[i]) {
                              SoundEvent sound = (SoundEvent)Registries.SOUND_EVENT.get(Identifier.of("voidcyan", "armor_warning"));
                              client.player.playSound(sound, 1.0F, 1.0F);
                           }

                           lastDurability[i] = percent;
                        }

                        if (percent > lastDurability[i]) {
                           lastDurability[i] = percent;
                        }

                        String durabilityText;
                        if (armorStatusDisplayMode == 0) {
                           durabilityText = percent + "%";
                        } else if (armorStatusDisplayMode == 1) {
                           durabilityText = currentDurability + "/" + maxDurability;
                        } else {
                           durabilityText = percent + "% (" + currentDurability + "/" + maxDurability + ")";
                        }

                        int textX;
                        int textY;
                        if (armorStatusOrientation == 1) {
                           int textWidth = (int)(client.textRenderer.getWidth(durabilityText) * 0.6F);
                           textX = itemX + (itemSize - textWidth) / 2;
                           textY = itemY - 8;
                        } else {
                           textX = x + 28;
                           textY = itemY + 6;
                        }

                        if (armorStatusOrientation == 1) {
                           context.getMatrices().pushMatrix();
                           context.getMatrices().translate(textX, textY);
                           context.getMatrices().scale(0.6F, 0.6F);
                           context.drawTextWithShadow(client.textRenderer, durabilityText, 0, 0, -1);
                           context.getMatrices().popMatrix();
                        } else {
                           context.drawTextWithShadow(client.textRenderer, durabilityText, textX, textY, -1);
                        }

                        if (percent <= armorStatusWarningThreshold && percent > 0) {
                           int warningY;
                           int warningX;
                           if (armorStatusOrientation == 1) {
                              warningX = itemX - 8;
                              warningY = itemY - 2;
                           } else {
                              warningX = x + 2;
                              warningY = itemY + 2;
                           }

                           context.fill(warningX - 1, warningY - 1, warningX + 7, warningY + 7, -16777216);
                           context.fill(warningX, warningY, warningX + 6, warningY + 6, -65536);
                           context.drawTextWithShadow(client.textRenderer, "!", warningX + 1, warningY, -1);
                        }

                        if (armorStatusShowDurabilityBar) {
                           int barY;
                           int barWidth;
                           int barX;
                           if (armorStatusOrientation == 1) {
                              barWidth = 16;
                              barX = itemX;
                              barY = itemY - 3;
                           } else {
                              barWidth = bgWidth - 35;
                              barX = x + 28;
                              barY = itemY + itemSize - 2;
                           }

                           int barHeight = 3;
                           int filledWidth = barWidth * percent / 100;
                           context.fill(barX, barY, barX + barWidth, barY + barHeight, -14540254);
                           context.fill(barX, barY, barX + barWidth, barY + 1, -11184811);
                           context.fill(barX, barY + barHeight - 1, barX + barWidth, barY + barHeight, -11184811);
                           int barColor = armorStatusDurabilityBarColor;
                           if (percent < 25) {
                              barColor = -65536;
                           } else if (percent < 50) {
                              barColor = -30720;
                           } else if (percent < 75) {
                              barColor = -256;
                           } else {
                              barColor = -16711936;
                           }

                           context.fill(barX, barY + 1, barX + filledWidth, barY + barHeight - 1, barColor);
                        }
                     } else if (!stack.isEmpty()) {
                        int infiniteX = armorStatusOrientation == 1 ? itemX + 25 : x + 28;
                        context.drawTextWithShadow(client.textRenderer, "8", infiniteX, itemY + 6, -16711936);
                     }
                  }
               }
            }
         }
      }
   }

   public static boolean isBotOrFloatingText(Entity entity) {
      if (!antiBot) {
         return false;
      } else if (entity instanceof ArmorStandEntity) {
         return true;
      } else {
         return entity instanceof DisplayEntity
            ? true
            : entity instanceof PlayerEntity player
               && MinecraftClient.getInstance().getNetworkHandler() != null
               && MinecraftClient.getInstance().getNetworkHandler().getPlayerListEntry(player.getUuid()) == null;
      }
   }

   public static String getKillType(LivingEntity living) {
      MinecraftClient mcClient = MinecraftClient.getInstance();
      if (mcClient != null && mcClient.player != null) {
         if (living == mcClient.player && mcClient.player.getHealth() <= 0.0F) {
            long now = System.currentTimeMillis();
            if (lastAttackedEntity instanceof EndCrystalEntity crystal && now - lastAttackTime < 5000L && mcClient.player.squaredDistanceTo(crystal) < 144.0) {
               return "crystal";
            } else {
               return lastInteractPos != null
                     && now - lastInteractTime < 5000L
                     && mcClient.player.squaredDistanceTo(lastInteractPos.getX(), lastInteractPos.getY(), lastInteractPos.getZ()) < 144.0
                  ? "anchor"
                  : "none";
            }
         } else if (living == mcClient.player) {
            return "none";
         } else {
            long now = System.currentTimeMillis();
            if (lastAttackedEntity instanceof EndCrystalEntity crystal && now - lastAttackTime < 5000L && living.squaredDistanceTo(crystal) < 144.0) {
               return "crystal";
            } else if (lastInteractPos != null
               && now - lastInteractTime < 5000L
               && living.squaredDistanceTo(lastInteractPos.getX(), lastInteractPos.getY(), lastInteractPos.getZ()) < 144.0) {
               return "anchor";
            } else {
               return living == lastAttackedEntity && now - lastAttackTime < 5000L ? "melee" : "none";
            }
         }
      } else {
         return "none";
      }
   }

   public static int getStatsHudWidth() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client != null && client.textRenderer != null) {
         int lineHeight = 10;
         int padX = 7;
         List<String> lines = buildStatsHudLines();
         if (lines.isEmpty()) {
            return 30;
         } else {
            int maxW = 0;

            for (String l : lines) {
               int w = client.textRenderer.getWidth(l);
               if (w > maxW) {
                  maxW = w;
               }
            }

            return maxW + padX * 2;
         }
      } else {
         return 120;
      }
   }

   public static int getStatsHudHeight() {
      int lineHeight = 10;
      int padTop = 6;
      int padBottom = 6;
      List<String> lines = buildStatsHudLines();
      return lines.isEmpty() ? 12 : padTop + lines.size() * (lineHeight + 1) - 1 + padBottom;
   }

   private static List<String> buildStatsHudLines() {
      List<String> lines = new ArrayList<>();
      if (statsHudShowKills) {
         lines.add("Kills: " + sessionKills);
      }

      if (statsHudShowDeaths) {
         lines.add("Deaths: " + sessionDeaths);
      }

      if (statsHudShowKD) {
         String kd = sessionDeaths > 0 ? String.format("%.2f", (double)sessionKills / sessionDeaths) : sessionKills + ".00";
         lines.add("K/D: " + kd);
      }

      if (statsHudShowPops) {
         lines.add("Totem Pops: " + sessionPops);
      }

      if (statsHudShowAnchors) {
         lines.add("Anchors: " + sessionAnchorKills);
      }

      if (statsHudShowCrystalKills) {
         lines.add("Crystal K: " + sessionCrystalKills);
      }

      if (statsHudShowCrystalDeaths) {
         lines.add("Crystal D: " + sessionCrystalDeaths);
      }

      if (statsHudShowClicks) {
         lines.add("Clicks: " + sessionClicks);
      }

      if (statsHudShowHits) {
         lines.add("Hits: " + sessionHits);
      }

      if (statsHudShowAttributeSwap) {
         String acc = sessionHits > 0 ? String.format("%.1f%%", (double)sessionAttributeSwaps / sessionHits * 100.0) : "0.0%";
         lines.add("Attr Swap: " + acc);
      }

      if (statsHudShowAccuracy) {
         String acc = sessionClicks > 0 ? String.format("%.1f%%", (double)sessionHits / sessionClicks * 100.0) : "0.0%";
         lines.add("Accuracy: " + acc);
      }

      if (statsHudShowDamage) {
         lines.add("Damage: " + String.format("%.1f", sessionDamage));
      }

      if (statsHudShowBlocksBroken) {
         lines.add("Broken: " + sessionBlocksBroken);
      }

      if (statsHudShowBlocksPlaced) {
         lines.add("Placed: " + sessionBlocksPlaced);
      }

      if (statsHudShowTime) {
         long sSec = sessionPlayTimeTicks / 20L;
         long d = sSec / 86400L;
         long h = sSec % 86400L / 3600L;
         long m = sSec % 3600L / 60L;
         long ss = sSec % 60L;
         StringBuilder sb = new StringBuilder();
         if (d > 0L) {
            sb.append(d).append("d ");
         }

         if (h > 0L || d > 0L) {
            sb.append(h).append("h ");
         }

         if (m > 0L || h > 0L || d > 0L) {
            sb.append(m).append("m ");
         }

         sb.append(ss).append("s");
         lines.add("Time: " + sb);
      }

      return lines;
   }

   public static void renderStatsHud(DrawContext context) {
      if (isStatsHudEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.currentScreen == null) {
            int x = 0;
            int y = 0;
            int lineHeight = 10;
            int padTop = 6;
            int padBottom = 6;
            int padX = 7;
            boolean allTime = statsHudStatMode == 1;
            int kills = allTime ? allTimeKills : sessionKills;
            int deaths = allTime ? allTimeDeaths : sessionDeaths;
            int pops = allTime ? allTimePops : sessionPops;
            int anchorKills = allTime ? allTimeAnchorKills : sessionAnchorKills;
            int crystalKills = allTime ? allTimeCrystalKills : sessionCrystalKills;
            int crystalDeaths = allTime ? allTimeCrystalDeaths : sessionCrystalDeaths;
            int clicks = allTime ? allTimeClicks : sessionClicks;
            int hits = allTime ? allTimeHits : sessionHits;
            int attrSwaps = allTime ? allTimeAttributeSwaps : sessionAttributeSwaps;
            double damage = allTime ? allTimeDamage : sessionDamage;
            int blocksBroken = allTime ? allTimeBlocksBroken : sessionBlocksBroken;
            int blocksPlaced = allTime ? allTimeBlocksPlaced : sessionBlocksPlaced;
            int crystPlaced = allTime ? allTimeCrystalsPlaced : sessionCrystalsPlaced;
            int crystBroken = allTime ? allTimeCrystalsBroken : sessionCrystalsBroken;
            int anchPlaced = allTime ? allTimeAnchorsPlaced : sessionAnchorsPlaced;
            int anchBlown = allTime ? allTimeAnchorsBlown : sessionAnchorsBlown;
            int anchCharged = allTime ? allTimeAnchorsCharged : sessionAnchorsCharged;
            long playTicks = allTime ? allTimePlayTimeTicks : sessionPlayTimeTicks;
            List<String> lines = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            if (statsHudShowKills) {
               lines.add("Kills: " + kills);
               colors.add(-11141291);
            }

            if (statsHudShowDeaths) {
               lines.add("Deaths: " + deaths);
               colors.add(-43691);
            }

            if (statsHudShowKD) {
               String kd = deaths > 0 ? String.format("%.2f", (double)kills / deaths) : kills + ".00";
               lines.add("K/D: " + kd);
               colors.add(-22016);
            }

            if (statsHudShowPops) {
               lines.add("Totem Pops: " + pops);
               colors.add(-43521);
            }

            if (statsHudShowAnchors) {
               lines.add("Anchors: " + anchorKills);
               colors.add(-5614081);
            }

            if (statsHudShowCrystalKills) {
               lines.add("Crystal K: " + crystalKills);
               colors.add(-65451);
            }

            if (statsHudShowCrystalDeaths) {
               lines.add("Crystal D: " + crystalDeaths);
               colors.add(-65536);
            }

            if (statsHudShowClicks) {
               lines.add("Clicks: " + clicks);
               colors.add(-1);
            }

            if (statsHudShowHits) {
               lines.add("Hits: " + hits);
               colors.add(-11141121);
            }

            if (statsHudShowAttributeSwap) {
               String acc = hits > 0 ? String.format("%.1f%%", (double)attrSwaps / hits * 100.0) : "0.0%";
               lines.add("Attr Swap: " + acc);
               colors.add(-30465);
            }

            if (statsHudShowAccuracy) {
               String acc = clicks > 0 ? String.format("%.1f%%", (double)hits / clicks * 100.0) : "0.0%";
               lines.add("Accuracy: " + acc);
               colors.add(-171);
            }

            if (statsHudShowDamage) {
               lines.add("Damage: " + String.format("%.1f", damage));
               colors.add(-30635);
            }

            if (statsHudShowBlocksBroken) {
               lines.add("Broken: " + blocksBroken);
               colors.add(-11141291);
            }

            if (statsHudShowBlocksPlaced) {
               lines.add("Placed: " + blocksPlaced);
               colors.add(-11184641);
            }

            if (statsHudShowCrystalsPlaced) {
               lines.add("Cry. Placed: " + crystPlaced);
               colors.add(-43521);
            }

            if (statsHudShowCrystalsBroken) {
               lines.add("Cry. Broken: " + crystBroken);
               colors.add(-43691);
            }

            if (statsHudShowAnchorsPlaced) {
               lines.add("Anch. Placed: " + anchPlaced);
               colors.add(-11141121);
            }

            if (statsHudShowAnchorsBlown) {
               lines.add("Anch. Blown: " + anchBlown);
               colors.add(-171);
            }

            if (statsHudShowAnchorsCharged) {
               lines.add("Glowstone: " + anchCharged);
               colors.add(-13312);
            }

            if (statsHudShowTime) {
               long sSecs = playTicks / 20L;
               long sD = sSecs / 86400L;
               long sH = sSecs % 86400L / 3600L;
               long sM = sSecs % 3600L / 60L;
               long sS = sSecs % 60L;
               StringBuilder sb = new StringBuilder();
               if (sD > 0L) {
                  sb.append(sD).append("d ");
               }

               if (sH > 0L || sD > 0L) {
                  sb.append(sH).append("h ");
               }

               if (sM > 0L || sH > 0L || sD > 0L) {
                  sb.append(sM).append("m ");
               }

               sb.append(sS).append("s");
               lines.add("Time: " + sb);
               colors.add(-171);
            }

            if (!lines.isEmpty()) {
               int maxTextWidth = 0;
               String modeLabel = allTime ? "[All-Time]" : "[Session]";
               maxTextWidth = client.textRenderer.getWidth(modeLabel);

               for (String line : lines) {
                  int w = client.textRenderer.getWidth(line);
                  if (w > maxTextWidth) {
                     maxTextWidth = w;
                  }
               }

               int width = maxTextWidth + padX * 2;
               int height = padTop + lines.size() * (lineHeight + 1) - 1 + padBottom;
               com.voidcyan.client.module.HudBox.draw(context, "Stats HUD", x, y, x + width, y + height);

               for (int i = 0; i < lines.size(); i++) {
                  context.drawTextWithShadow(client.textRenderer, lines.get(i), x + padX, y + padTop + i * (lineHeight + 1), colors.get(i));
               }
            }
         }
      }
   }

   public static void renderComboCounter(DrawContext context) {
      if (currentCombo > 0) {
         if (System.currentTimeMillis() - lastComboHitTime > comboTimeout) {
            currentCombo = 0;
         } else {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.currentScreen == null) {
               float timeSinceHit = (float)(System.currentTimeMillis() - lastComboHitTime);
               float scale = 1.0F;
               if (timeSinceHit < 200.0F) {
                  scale = 1.0F + 0.5F * (1.0F - timeSinceHit / 200.0F);
               }

               String comboText = currentCombo + " Combo";
               int textWidth = client.textRenderer.getWidth(comboText);
               int x = 0;
               int y = 0;
               com.voidcyan.client.module.HudBox.draw(context, "Combo Counter", x, y, x + textWidth + 10, y + 20);
               context.getMatrices().pushMatrix();
               context.getMatrices().translate(x + 5 + textWidth / 2.0F, y + 5 + 4.0F);
               context.getMatrices().scale(scale, scale);
               context.getMatrices().translate(-(x + 5 + textWidth / 2.0F), -(y + 5 + 4.0F));
               context.drawTextWithShadow(client.textRenderer, comboText, x + 5, y + 5, -43691);
               context.getMatrices().popMatrix();
            }
         }
      }
   }

   public static void renderNotifications(DrawContext context) {
      if (isNotificationsEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            activeNotifications.removeIf(Notification::isExpired);
            float slide = 1.0F;
            int yOffset = 0;

            for (Notification notif : activeNotifications) {
               String text = notif.message;
               int textWidth = client.textRenderer.getWidth(text);
               long elapsed = System.currentTimeMillis() - notif.startTime;
               if (elapsed < 300L) {
                  slide = (float)elapsed / 300.0F;
                  slide = (float)Math.pow(slide, 0.5);
               } else if (notif.duration - elapsed < 300L) {
                  slide = (float)(notif.duration - elapsed) / 300.0F;
                  slide = (float)Math.pow(slide, 2.0);
               } else {
                  slide = 1.0F;
               }

               int renderY = (int)(yOffset * slide);
               com.voidcyan.client.module.HudBox.draw(context, "Notifications", 0, renderY, textWidth + 10, renderY + 20);
               int barWidth = (int)((textWidth + 10) * (1.0F - (float)elapsed / (float)notif.duration));
               if (barWidth < 0) {
                  barWidth = 0;
               }

               context.fill(0, renderY + 18, barWidth, renderY + 19, getPrimaryColor());
               context.drawTextWithShadow(client.textRenderer, text, 5, renderY + 5, -1);
               yOffset += 25;
            }
         }
      }
   }

   public static void renderPingDisplay(DrawContext context) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null && client.getNetworkHandler() != null) {
         if (client.currentScreen == null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry == null) {
               for (PlayerListEntry e : client.getNetworkHandler().getPlayerList()) {
                  if (e.getProfile() != null && e.getProfile().name().equals(client.player.getName().getString())) {
                     entry = e;
                     break;
                  }
               }
            }

            var pingLog = client.getDebugHud().getPingLog();
            int ping = pingLog.getLength() > 0 ? (int)pingLog.get(pingLog.getLength() - 1) : 0;
            if (ping <= 0) ping = entry != null ? entry.getLatency() : 0;
            if (ping <= 0 && client.getCurrentServerEntry() != null) {
               ping = (int)client.getCurrentServerEntry().ping;
            }

            if (ping > 0) {
               lastKnownPing = ping;
            } else {
               ping = lastKnownPing;
            }

            boolean isLocal = client.isInSingleplayer() || client.getCurrentServerEntry() != null && client.getCurrentServerEntry().isLocal();
            String pingText = isLocal ? "Ping: SP" : "Ping: " + ping + "ms";
            int boxW = com.voidcyan.client.module.HudBox.textWidth(client.textRenderer, pingText) + 12;
            int boxH = 20;
            // Colored only when it's worth noticing
            int color = isLocal || ping <= 80 ? com.voidcyan.client.module.HudPaint.text() : ping <= 150 ? 0xFFFFD166 : 0xFFFF6B6B;

            int x = 0;
            int y = 0;
            com.voidcyan.client.module.HudBox.draw(context, "Ping Display", x, y, x + boxW, y + boxH);
            com.voidcyan.client.module.HudBox.text(context, client.textRenderer, "Ping Display", pingText, x + 6, y + 6, color);
         }
      }
   }

   public static void renderReachDisplay(DrawContext context) {
      if (isReachDisplayEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            if (client.currentScreen == null) {
               if (System.currentTimeMillis() - lastReachTime <= 3000L) {
                  String reachText = String.format("Reach: %.2f", lastReachDistance);
                  hudLine(context, client.textRenderer, "ReachDisplay", reachText, com.voidcyan.client.module.HudPaint.text());
               }
            }
         }
      }
   }

   public static void renderSpeedDisplay(DrawContext context) {
      if (isSpeedDisplayEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            if (client.currentScreen == null) {
               double dx = client.player.getVelocity().x;
               double dz = client.player.getVelocity().z;
               double speed = Math.sqrt(dx * dx + dz * dz) * 20.0;
               String text = String.format("Speed: %.2f BPS", speed);
               hudLine(context, client.textRenderer, "SpeedDisplay", text, com.voidcyan.client.module.HudPaint.text());
            }
         }
      }
   }

   public static void renderBiomeDisplay(DrawContext context) {
      if (isBiomeDisplayEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null && client.world != null) {
            if (client.currentScreen == null) {
               BlockPos pos = client.player.getBlockPos();
               RegistryEntry<Biome> biomeEntry = client.world.getBiome(pos);
               String biomeName = biomeEntry.getKey().map(key -> key.getValue().getPath()).orElse("unknown");
               String[] words = biomeName.split("_");
               StringBuilder formattedName = new StringBuilder();

               for (String word : words) {
                  if (word.length() > 0) {
                     formattedName.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(" ");
                  }
               }

               String text = "Biome: " + formattedName.toString().trim();
               hudLine(context, client.textRenderer, "BiomeDisplay", text, com.voidcyan.client.module.HudPaint.text());
            }
         }
      }
   }

   public static int getEntityCounterWidth() {
      return !isEntityCounterEnabled ? 100 : 80;
   }

   public static int getEntityCounterHeight() {
      if (!isEntityCounterEnabled) {
         return 60;
      } else {
         int linesCount = 0;
         if (entityCounterShowPlayers) {
            linesCount++;
         }

         if (entityCounterShowHostile) {
            linesCount++;
         }

         if (entityCounterShowAnimals) {
            linesCount++;
         }

         if (entityCounterShowItems) {
            linesCount++;
         }

         if (entityCounterShowTotal) {
            linesCount++;
         }

         return linesCount == 0 ? 20 : linesCount * 10 + 8;
      }
   }

   public static void renderEntityCounter(DrawContext context) {
      if (isEntityCounterEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null && client.world != null) {
            if (client.currentScreen == null || client.currentScreen instanceof EditHudScreen) {
               int players = 0;
               int hostile = 0;
               int animals = 0;
               int items = 0;
               ChunkPos playerChunk = entityCounterCurrentChunkOnly ? new ChunkPos(client.player.getBlockPos()) : null;

               for (Entity entity : client.world.getEntities()) {
                  if (entity != null && (!entityCounterCurrentChunkOnly || new ChunkPos(entity.getBlockPos()).equals(playerChunk))) {
                     if (entity instanceof PlayerEntity && entity != client.player) {
                        players++;
                     } else if (entity instanceof HostileEntity) {
                        hostile++;
                     } else if (entity instanceof AnimalEntity) {
                        animals++;
                     } else if (entity instanceof ItemEntity) {
                        items++;
                     }
                  }
               }

               List<String> lines = new ArrayList<>();
               List<Integer> colors = new ArrayList<>();
               if (entityCounterShowPlayers) {
                  lines.add("Players: " + players);
                  colors.add(-11141291);
               }

               if (entityCounterShowHostile) {
                  lines.add("Hostile: " + hostile);
                  colors.add(-43691);
               }

               if (entityCounterShowAnimals) {
                  lines.add("Animals: " + animals);
                  colors.add(-171);
               }

               if (entityCounterShowItems) {
                  lines.add("Items: " + items);
                  colors.add(-11141121);
               }

               if (entityCounterShowTotal) {
                  lines.add("Total: " + (players + hostile + animals + items));
                  colors.add(-1);
               }

               if (!lines.isEmpty()) {
                  int maxWidth = 0;

                  for (String line : lines) {
                     int w = client.textRenderer.getWidth(line);
                     if (w > maxWidth) {
                        maxWidth = w;
                     }
                  }

                  int pw = maxWidth + 10;
                  int ph = lines.size() * 10 + 8;
                  com.voidcyan.client.module.HudBox.draw(context, "EntityCounter", 0, 0, pw, ph);

                  for (int i = 0; i < lines.size(); i++) {
                     context.drawTextWithShadow(client.textRenderer, lines.get(i), 5, 4 + i * 10, colors.get(i));
                  }
               }
            }
         }
      }
   }

   private static final DateTimeFormatter CLOCK_24H = DateTimeFormatter.ofPattern("HH:mm:ss");
   private static final DateTimeFormatter CLOCK_12H = DateTimeFormatter.ofPattern("hh:mm:ss a");
   private static final DateTimeFormatter CLOCK_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

   public static String irlClockText() {
      String text = "Time: " + LocalTime.now().format(isIrlClock24Hour ? CLOCK_24H : CLOCK_12H);
      return isIrlDateEnabled ? LocalDate.now().format(CLOCK_DATE) + " " + text : text;
   }

   public static void renderIrlClock(DrawContext context) {
      if (isIrlClockEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            if (client.currentScreen == null) {
               String text = irlClockText();

               int textWidth = client.textRenderer.getWidth(text);
               float scale = irlClockScale;
               int boxWidth = textWidth + 10;
               int boxHeight = 20;
               com.voidcyan.client.module.HudBox.draw(context, "IRL Clock", 0, 0, boxWidth, boxHeight);
               context.drawTextWithShadow(client.textRenderer, text, 5, 5, -1);
            }
         }
      }
   }

   public static void renderTotemCounter(DrawContext context) {
      if (isTotemCounterEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            if (client.currentScreen == null) {
               int totems = 0;

               for (int i = 0; i < client.player.getInventory().size(); i++) {
                  if (client.player.getInventory().getStack(i).getItem() == Items.TOTEM_OF_UNDYING) {
                     totems += client.player.getInventory().getStack(i).getCount();
                  }
               }

               String text = "Totems: " + totems;
               hudLine(context, client.textRenderer, "TotemCounter", text, com.voidcyan.client.module.HudPaint.text());
            }
         }
      }
   }

   public static void renderArrowCounter(DrawContext context) {
      if (isArrowCounterEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null) {
            if (client.currentScreen == null) {
               int arrows = 0;

               for (int i = 0; i < client.player.getInventory().size(); i++) {
                  Item item = client.player.getInventory().getStack(i).getItem();
                  if (item == Items.ARROW || item == Items.SPECTRAL_ARROW || item == Items.TIPPED_ARROW) {
                     arrows += client.player.getInventory().getStack(i).getCount();
                  }
               }

               String text = "Arrows: " + arrows;
               hudLine(context, client.textRenderer, "ArrowCounter", text, com.voidcyan.client.module.HudPaint.text());
            }
         }
      }
   }

   public static void renderPackDisplay(DrawContext context) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.currentScreen == null) {
         Collection<String> enabledPacks = client.getResourcePackManager().getEnabledIds();
         List<String> displayPacks = new ArrayList<>();

         for (String id : enabledPacks) {
            if (id.startsWith("file/") || id.equals("programmer_art") || id.equals("high_contrast")) {
               displayPacks.add(id);
            }
         }

         if (displayPacks.isEmpty()) {
            displayPacks.add("Default");
         }

         int maxW = 120;
         int maxTextW = 0;
         List<String> renderedTexts = new ArrayList<>();

         for (String activePack : displayPacks) {
            String packText = activePack;
            if (activePack.startsWith("file/")) {
               packText = activePack.substring(5);
            }

            if (client.textRenderer.getWidth(packText) > maxW) {
               packText = client.textRenderer.trimToWidth(packText, maxW - 10) + "...";
            }

            int w = client.textRenderer.getWidth(packText);
            if (w > maxTextW) {
               maxTextW = w;
            }

            renderedTexts.add(packText);
         }

         int rowHeight = 16;
         int boxH = renderedTexts.size() * rowHeight + 10;
         int boxW = maxTextW + 16 + 10;
         int x = 0;
         int y = 0;
         com.voidcyan.client.module.HudBox.draw(context, "Pack Display", x, y, x + boxW, y + boxH);
         int yOff = y + 5;

         for (String text : renderedTexts) {
            context.drawTextWithShadow(client.textRenderer, "- " + text, x + 5, yOff, -1);
            yOff += rowHeight;
         }
      }
   }

   public static void renderBlockIndicator(DrawContext context) {
      BlockIndicatorManager.render(context);
   }

   public static void renderTpsDisplay(DrawContext context) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.currentScreen == null) {
         String tpsText = String.format("TPS: %.1f", currentTps);
         int textWidth = client.textRenderer.getWidth(tpsText);
         int color = currentTps >= 18.0 ? com.voidcyan.client.module.HudPaint.text() : currentTps >= 15.0 ? 0xFFFFD166 : 0xFFFF6B6B;

         int x = 0;
         int y = 0;
         hudLine(context, client.textRenderer, "TPS Display", tpsText, color);
      }
   }

   public static void resetAllHudPositions(MinecraftClient client) {
      if (client != null && client.getWindow() != null) {
         int w = HudScale.logicalWidth();
         int midX = w / 2;
         int topY = 50;
         invHudX = midX;
         invHudY = topY;
         fpsCounterX = midX;
         fpsCounterY = topY;
         coordinatesX = midX;
         coordinatesY = topY;
         cpsX = midX;
         cpsY = topY;
         keystrokesX = midX;
         keystrokesY = topY;
         compassX = midX;
         compassY = topY;
         targetHudX = midX;
         targetHudY = topY;
         statsHudX = midX;
         statsHudY = topY;
         armorStatusX = midX;
         armorStatusY = topY;
         comboCounterX = midX;
         comboCounterY = topY;
         pingDisplayX = midX;
         pingDisplayY = topY;
         serverInfoX = midX;
         serverInfoY = topY;
         packDisplayX = midX;
         packDisplayY = topY;
         blockIndicatorX = midX;
         blockIndicatorY = topY;
         tpsDisplayX = midX;
         tpsDisplayY = topY;
         stopwatchX = midX;
         stopwatchY = topY;
         watermarkX = midX;
         watermarkY = topY;
         arrayListX = midX;
         arrayListY = topY;
         fpsGraphX = midX;
         fpsGraphY = topY;
         mouseStrokesX = midX;
         mouseStrokesY = topY;
         saveConfig();
      }
   }

   public static void renderDeathInfo(DrawContext context) {
      DeathInfoManager.render(context);
   }

   public static void renderWaypointHud(DrawContext context) {
      WaypointRenderer.renderHud(context);
   }

   public static void renderChatHeads(DrawContext context) {
      if (isChatHeadsEnabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null && client.world != null) {
            if (client.currentScreen == null) {
               ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
               if (networkHandler != null) {
                  List<PlayerEntity> players = client.world
                     .getEntitiesByClass(PlayerEntity.class, client.player.getBoundingBox().expand(64.0), entity -> entity != client.player);
                  if (!players.isEmpty()) {
                     int x = 0;
                     int y = 0;
                     int iconSize = 24;
                     int gap = 4;
                     int rows = (int)Math.ceil(Math.sqrt(players.size()));
                     int startX = x;
                     int startY = y;
                     context.fill(x, y, x + rows * (iconSize + gap), y + rows * (iconSize + gap), Integer.MIN_VALUE);
                     context.fill(x, y, x + rows * (iconSize + gap), y + 1, getPrimaryColor());
                     context.fill(x, y, x + 1, y + rows * (iconSize + gap), getPrimaryColor());
                     context.fill(x + rows * (iconSize + gap) - 1, y, x + rows * (iconSize + gap), y + rows * (iconSize + gap), getPrimaryColor());
                     context.fill(x, y + rows * (iconSize + gap) - 1, x + rows * (iconSize + gap), y + rows * (iconSize + gap), getPrimaryColor());
                     int idx = 0;

                     for (PlayerEntity player : players) {
                        int row = idx / rows;
                        int col = idx % rows;
                        int iconX = startX + col * (iconSize + gap);
                        int iconY = startY + row * (iconSize + gap);
                        context.fill(iconX, iconY, iconX + iconSize, iconY + iconSize, -2136298838);
                        context.fill(iconX + 2, iconY + 2, iconX + iconSize - 2, iconY + iconSize - 2, -2130706433);
                        String playerName = player.getName().getString();
                        int nameWidth = client.textRenderer.getWidth(playerName);
                        context.drawTextWithShadow(client.textRenderer, playerName, iconX + iconSize / 2 - nameWidth / 2, iconY + iconSize + 2, -1);
                        idx++;
                     }
                  }
               }
            }
         }
      }
   }

   public static void updateMainBackground() {
      if (mainBackground != null) {
         mainBackground.close();
      }

      if (guiBackgroundImagePath != null && !guiBackgroundImagePath.isEmpty()) {
         mainBackground = new AnimatedTexture(guiBackgroundImagePath, "voidcyan", "main_bg");
      } else {
         mainBackground = null;
      }
   }

   public static NativeImage loadAnyImage(String path) throws Exception {
      File file = new File(path);
      if (!file.exists()) {
         throw new FileNotFoundException("File not found: " + path);
      } else {
         try {
            InputStream is = Files.newInputStream(file.toPath());
            NativeImage img = NativeImage.read(is);
            is.close();
            return img;
         } catch (Exception var6) {
            BufferedImage bimg = ImageIO.read(file);
            if (bimg == null) {
               throw new Exception("ImageIO could not read the image");
            } else {
               ByteArrayOutputStream baos = new ByteArrayOutputStream();
               ImageIO.write(bimg, "png", baos);
               byte[] bytes = baos.toByteArray();
               ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
               return NativeImage.read(bais);
            }
         }
      }
   }

   public static class ViewModelSettings {
      public boolean enabled = true;
      public float x = 0.0F;
      public float y = 0.0F;
      public float z = 0.0F;
      public float rotX = 0.0F;
      public float rotY = 0.0F;
      public float rotZ = 0.0F;
      public float scale = 1.0F;

      public String serialize() {
         return this.enabled + "," + this.x + "," + this.y + "," + this.z + "," + this.rotX + "," + this.rotY + "," + this.rotZ + "," + this.scale;
      }

      public static VoidCyanClient.ViewModelSettings deserialize(String s) {
         try {
            String[] p = s.split(",");
            VoidCyanClient.ViewModelSettings v = new VoidCyanClient.ViewModelSettings();
            v.enabled = Boolean.parseBoolean(p[0]);
            v.x = Float.parseFloat(p[1]);
            v.y = Float.parseFloat(p[2]);
            v.z = Float.parseFloat(p[3]);
            v.rotX = Float.parseFloat(p[4]);
            v.rotY = Float.parseFloat(p[5]);
            v.rotZ = Float.parseFloat(p[6]);
            v.scale = Float.parseFloat(p[7]);
            return v;
         } catch (Exception var3) {
            return new VoidCyanClient.ViewModelSettings();
         }
      }
   }
}
