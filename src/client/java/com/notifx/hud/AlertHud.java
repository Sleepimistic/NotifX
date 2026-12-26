package com.notifx.hud;

import com.notifx.NotifX;
import com.notifx.alert.Alert;
import com.notifx.alert.AlertManager;
import com.notifx.alert.AlertSeverity;
import com.notifx.config.ContentAlignment;
import com.notifx.config.HudAnchor;
import com.notifx.config.IslandStyle;
import com.notifx.config.ModConfig;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

/**
 * Dynamic Island style alert popup.
 *
 * <p>One near-black pill attaches to the top edge by default, expands smoothly from a slim
 * capsule, holds up to a few alert rows, and collapses back when the last alert leaves.
 * Length, vertical size and text size are independent controls so the island can be stretched
 * into a long, low ribbon with compact text.</p>
 */
public final class AlertHud implements HudElement {
    private static final int TOP_PAD = 2;
    private static final int BOTTOM_PAD = 4;
    private static final int ROW_HEIGHT = 30;
    private static final int COLLAPSED_WIDTH = 64;
    private static final int COLLAPSED_HEIGHT = 10;

    public static final int MIN_WIDTH = 120;
    public static final int MAX_BANNER_WIDTH = 1200;
    public static final float MIN_HEIGHT_SCALE = 0.6F;
    public static final float MAX_HEIGHT_SCALE = 2.0F;
    public static final float MIN_TEXT_SCALE = 0.5F;
    public static final float MAX_TEXT_SCALE = 1.25F;
    public static final float MIN_OVERALL_SCALE = 0.5F;
    public static final float MAX_OVERALL_SCALE = 2.0F;
    /** Reference length used by dynamic text sizing: 240 px long = 1.0x width factor. */
    public static final float DYNAMIC_TEXT_REFERENCE_WIDTH = 240.0F;
    public static final float DYNAMIC_TEXT_MIN = 0.35F;
    public static final float DYNAMIC_TEXT_MAX = 2.0F;

    public static final int EDITOR_PREVIEW_ROWS = 2;

    private static final int BADGE_CENTER_X = 20;
    private static final int TEXT_X_WITH_ICON = 38;
    private static final int TEXT_X_NO_ICON = 16;
    private static final int RIGHT_PADDING = 12;
    private static final int PROGRESS_MARGIN = 12;

    private static final int INTRO_MS = 240;
    private static final int EXIT_MS = 220;
    private static final float WIDTH_TAU = 0.060F;
    private static final float HEIGHT_TAU = 0.065F;
    private static final float ALPHA_TAU = 0.045F;
    private static final float CLOSE_ALPHA_TAU = 0.040F;
    private static final float CLOSE_SIZE_TAU = 0.050F;

    private final List<Row> rows = new ArrayList<>();

    private float displayWidth = 0.0F;
    private float displayHeight = 0.0F;
    private float displayAlpha = 0.0F;
    private long lastFrameMs = 0L;
    private boolean closing = false;
    private long closingStartMs = 0L;
    private AlertSeverity lastSeverity = AlertSeverity.INFO;

    // ---------------------------------------------------------------------------------------------
    // Shared metrics (used by the HUD and the layout editor preview)
    // ---------------------------------------------------------------------------------------------

    public static float overallScale(ModConfig cfg) {
        return clamp((float) cfg.scale, MIN_OVERALL_SCALE, MAX_OVERALL_SCALE);
    }

    public static float heightScale(ModConfig cfg) {
        return clamp((float) cfg.heightScale, MIN_HEIGHT_SCALE, MAX_HEIGHT_SCALE);
    }

    /** User-configured base text scale (static mode) or base multiplier (dynamic mode). */
    public static float baseTextScale(ModConfig cfg) {
        return clamp((float) cfg.textScale, MIN_TEXT_SCALE, MAX_TEXT_SCALE);
    }

    /** Backwards-compatible alias for the base text scale value. */
    public static float textScale(ModConfig cfg) {
        return baseTextScale(cfg);
    }

    /**
     * Effective text scale at a given island length. In dynamic mode the text scales with the
     * pill: baseTextScale * (length / 240) * heightScale, clamped so it stays readable.
     */
    public static float effectiveTextScale(ModConfig cfg, float logicalWidth, float heightScale) {
        float base = baseTextScale(cfg);
        if (!cfg.dynamicTextScale) {
            return base;
        }
        float widthFactor = logicalWidth / DYNAMIC_TEXT_REFERENCE_WIDTH;
        return clamp(base * widthFactor * heightScale, DYNAMIC_TEXT_MIN, DYNAMIC_TEXT_MAX);
    }

    /** Logical (pre-overall-scale) island length after clamping to the configured and on-screen limits. */
    public static float effectiveLogicalWidth(ModConfig cfg, int guiWidth, float overallScale) {
        float scale = Math.max(0.1F, overallScale);
        float maxByScreen = (guiWidth - 16.0F) / scale;
        float maxAllowed = Math.max((float) MIN_WIDTH, Math.min((float) MAX_BANNER_WIDTH, maxByScreen));
        return clamp((float) cfg.bannerWidth, MIN_WIDTH, maxAllowed);
    }

    /** Maximum logical length that can be configured at the current screen width / overall scale. */
    public static float maxConfigurableWidth(int guiWidth, float overallScale) {
        float scale = Math.max(0.1F, overallScale);
        return Math.max((float) MIN_WIDTH, Math.min((float) MAX_BANNER_WIDTH, (guiWidth - 16.0F) / scale));
    }

    /**
     * Extra top spacing selected by the user for TOP_PANEL style (0 = no extra gap; the info
     * starts near the top edge). The concave neck shape itself is drawn from the island's actual
     * height and is independent of this content offset.
     */
    public static float neckAllowance(ModConfig cfg, float hs) {
        if (cfg.islandStyle != IslandStyle.TOP_PANEL) {
            return 0.0F;
        }
        return clamp((float) cfg.topPanelTopSpace, 0.0F, 48.0F) * hs;
    }

    /** Row height for a given length and vertical scale, growing if text needs more room. */
    public static float rowHeightForScale(ModConfig cfg, float logicalWidth, float hs) {
        float ts = effectiveTextScale(cfg, logicalWidth, hs);
        return Math.max(ROW_HEIGHT * hs, 19.0F * ts + 9.0F * hs);
    }

    public static float rowHeight(ModConfig cfg, float logicalWidth) {
        return rowHeightForScale(cfg, logicalWidth, heightScale(cfg));
    }

    public static float previewHeightForScale(ModConfig cfg, float logicalWidth, float hs) {
        return neckAllowance(cfg, hs)
                + (TOP_PAD + BOTTOM_PAD) * hs
                + rowHeightForScale(cfg, logicalWidth, hs) * EDITOR_PREVIEW_ROWS;
    }

    public static float editorPreviewHeight(ModConfig cfg, float logicalWidth) {
        return previewHeightForScale(cfg, logicalWidth, heightScale(cfg));
    }

    public static float editorSinglePreviewHeight(ModConfig cfg, float logicalWidth) {
        float hs = heightScale(cfg);
        return neckAllowance(cfg, hs) + (TOP_PAD + BOTTOM_PAD) * hs + rowHeight(cfg, logicalWidth);
    }

    // ---------------------------------------------------------------------------------------------
    // Live HUD rendering
    // ---------------------------------------------------------------------------------------------

    // Fabric API 26.4+ calls the single-argument HudElement method.
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        render(graphics);
    }

    // Fabric API 26.2/26.3 calls the two-argument HudElement method.
    public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        render(graphics);
    }

    private void render(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        ModConfig cfg = ModConfig.get();
        if (!cfg.enabled || AlertManager.isPaused() || mc.player == null || mc.level == null) {
            resetState();
            return;
        }

        long now = System.currentTimeMillis();
        List<Alert> active = AlertManager.visibleAlerts();
        if (active.isEmpty() && rows.isEmpty() && !closing && displayAlpha <= 0.001F) {
            resetState();
            return;
        }

        float dt = lastFrameMs == 0L ? 0.016F : clamp((now - lastFrameMs) / 1000.0F, 0.001F, 0.05F);
        lastFrameMs = now;

        syncRows(active, now);
        if (!cfg.enableAnimations) {
            rows.removeIf(row -> !row.active);
        }
        Font font = mc.font;

        if (!rows.isEmpty()) {
            closing = false;
        } else if (!closing) {
            closing = true;
            closingStartMs = now;
        }

        float scale = overallScale(cfg);
        float hs = heightScale(cfg);
        float logicalWidth = effectiveLogicalWidth(cfg, graphics.guiWidth(), scale);

        float targetWidth;
        float targetHeight;
        float targetAlpha;

        if (rows.isEmpty()) {
            targetWidth = COLLAPSED_WIDTH;
            targetHeight = COLLAPSED_HEIGHT;
            targetAlpha = 0.0F;
        } else {
            float rowH = rowHeight(cfg, logicalWidth);
            float stackHeight = 0.0F;
            for (Row row : rows) {
                if (row.active) {
                    if (cfg.enableAnimations) {
                        row.presence = smoothStep(clamp((now - row.appearMs) / (float) INTRO_MS));
                        row.contentAlpha = smoothStep(clamp((row.presence - 0.10F) / 0.90F));
                        row.slide = -(1.0F - row.presence) * 8.0F;
                    } else {
                        row.presence = 1.0F;
                        row.contentAlpha = 1.0F;
                        row.slide = 0.0F;
                    }
                    row.sortKey = row.lastActiveIndex;
                } else {
                    float t = clamp((now - row.exitStartMs) / (float) EXIT_MS);
                    row.presence = 1.0F - smoothStep(t);
                    float fade = 1.0F - t;
                    row.contentAlpha = fade * fade;
                    row.slide = -t * 6.0F;
                    row.sortKey = row.exitIndex - 0.25;
                }
                stackHeight += rowH * row.presence;
            }
            rows.sort(Comparator.comparingDouble(row -> row.sortKey));

            targetWidth = logicalWidth;
            targetHeight = neckAllowance(cfg, hs) + (TOP_PAD + BOTTOM_PAD) * hs + stackHeight;
            targetAlpha = 1.0F;
            lastSeverity = topSeverity();
        }

        if (displayWidth <= 0.01F && displayHeight <= 0.01F) {
            displayWidth = COLLAPSED_WIDTH;
            displayHeight = COLLAPSED_HEIGHT;
            displayAlpha = 0.0F;
        }

        if (cfg.enableAnimations) {
            if (closing) {
                displayWidth = approach(displayWidth, targetWidth, dt, CLOSE_SIZE_TAU);
                displayHeight = approach(displayHeight, targetHeight, dt, CLOSE_SIZE_TAU);
                displayAlpha = approach(displayAlpha, 0.0F, dt, CLOSE_ALPHA_TAU);
            } else {
                displayWidth = approach(displayWidth, targetWidth, dt, WIDTH_TAU);
                displayHeight = approach(displayHeight, targetHeight, dt, HEIGHT_TAU);
                displayAlpha = approach(displayAlpha, 1.0F, dt, ALPHA_TAU);
            }
        } else {
            displayWidth = targetWidth;
            displayHeight = targetHeight;
            displayAlpha = targetAlpha;
        }

        if (closing) {
            boolean collapsed = displayAlpha < 0.015F
                    && Math.abs(displayWidth - COLLAPSED_WIDTH) < 6.0F
                    && Math.abs(displayHeight - COLLAPSED_HEIGHT) < 4.0F;
            if (collapsed || now - closingStartMs > 450L) {
                resetState();
                return;
            }
        }
        if (displayAlpha <= 0.004F || displayWidth <= 0.5F || displayHeight <= 0.5F) {
            if (closing) {
                resetState();
            }
            return;
        }

        float totalWidth = displayWidth * scale;
        float totalHeight = displayHeight * scale;
        HudAnchor anchor = cfg.anchor == null ? HudAnchor.TOP_CENTER : cfg.anchor;
        float baseX = anchor.anchorX(graphics.guiWidth(), totalWidth) + cfg.offsetX;
        float baseY = anchor.anchorY(graphics.guiHeight(), totalHeight) + cfg.offsetY;

        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(baseX, baseY);
        pose.scale(scale, scale);
        drawIsland(graphics, font, cfg, displayWidth, displayHeight, displayAlpha, now, closing);
        pose.popMatrix();
    }

    /** Draw a two-row sample using the exact live rendering code, for the layout editor. */
    public void renderEditorPreview(
            GuiGraphicsExtractor graphics,
            Font font,
            ModConfig cfg,
            float screenX,
            float screenY,
            float logicalWidth,
            float logicalHeight,
            long now
    ) {
        rows.clear();
        rows.add(previewRow(
                1L,
                AlertSeverity.CRITICAL,
                "No totem in offhand",
                "1 totem left - equip it now",
                new ItemStack(Items.TOTEM_OF_UNDYING),
                null,
                -1,
                now
        ));
        rows.add(previewRow(
                2L,
                AlertSeverity.WARNING,
                "Strength expires soon",
                "9 seconds remaining",
                ItemStack.EMPTY,
                Hud.getMobEffectSprite(MobEffects.STRENGTH),
                -1,
                now
        ));
        lastSeverity = topSeverity();

        float scale = overallScale(cfg);
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(screenX, screenY);
        pose.scale(scale, scale);
        drawIsland(graphics, font, cfg, logicalWidth, logicalHeight, 1.0F, now, false);
        pose.popMatrix();

        rows.clear();
        lastSeverity = AlertSeverity.INFO;
    }

    /**
     * Draw a single-row preview of one customized notification inside a box of maxWidth x
     * maxHeight screen pixels. Used by the Notifications tuning tab. Returns the drawn width.
     */
    public float renderNotificationPreview(
            GuiGraphicsExtractor graphics,
            Font font,
            ModConfig cfg,
            float boxX,
            float boxY,
            float maxWidth,
            float maxHeight,
            AlertSeverity severity,
            String title,
            String detail,
            ItemStack icon,
            Identifier effectSprite,
            int accentOverrideRgb,
            long now
    ) {
        float hs = heightScale(cfg);
        float logicalWidth = Math.min((float) cfg.bannerWidth, Math.max((float) MIN_WIDTH, maxWidth));
        logicalWidth = clamp(logicalWidth, MIN_WIDTH, MAX_BANNER_WIDTH);
        float logicalHeight = editorSinglePreviewHeight(cfg, logicalWidth);
        float previewScale = Math.min(1.0F, Math.min(maxWidth / logicalWidth, maxHeight / logicalHeight));
        previewScale = Math.max(0.2F, previewScale);

        rows.clear();
        rows.add(previewRow(
                1L,
                severity,
                title == null ? "" : title,
                detail == null ? "" : detail,
                icon == null ? ItemStack.EMPTY : icon,
                effectSprite,
                accentOverrideRgb,
                now
        ));
        lastSeverity = severity;

        float drawWidth = logicalWidth * previewScale;
        float px = boxX + Math.max(0.0F, (maxWidth - drawWidth) / 2.0F);
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(px, boxY);
        pose.scale(previewScale, previewScale);
        drawIsland(graphics, font, cfg, logicalWidth, logicalHeight, 1.0F, now, false);
        pose.popMatrix();

        rows.clear();
        lastSeverity = AlertSeverity.INFO;
        return drawWidth;
    }

    /**
     * Draw a small live sample of a specific island style inside a box. Used by the style
     * picker and the setup wizard so each option can be previewed before choosing it.
     */
    public static void renderIslandStylePreview(
            GuiGraphicsExtractor graphics,
            Font font,
            ModConfig cfg,
            IslandStyle style,
            float boxX,
            float boxY,
            float maxWidth,
            float maxHeight,
            long now
    ) {
        IslandStyle previous = cfg.islandStyle;
        try {
            cfg.islandStyle = style == null ? IslandStyle.CAPSULE : style;
            AlertHud preview = new AlertHud();
            preview.renderNotificationPreview(
                    graphics, font, cfg,
                    boxX, boxY, maxWidth, maxHeight,
                    AlertSeverity.CRITICAL,
                    "Low health",
                    "2 hearts left",
                    new ItemStack(Items.GOLDEN_APPLE),
                    null,
                    -1,
                    now
            );
        } finally {
            cfg.islandStyle = previous;
        }
    }

    private static Row previewRow(
            long id,
            AlertSeverity severity,
            String title,
            String detail,
            ItemStack icon,
            Identifier effectSprite,
            int accentOverrideRgb,
            long now
    ) {
        Row row = new Row(id);
        row.title = title;
        row.detail = detail;
        row.icon = icon;
        row.effectSprite = effectSprite;
        row.accentOverrideRgb = accentOverrideRgb;
        row.severity = severity;
        row.createdAtMs = now - 1000L;
        row.expiresAtMs = now + 3000L;
        row.durationMs = 4000L;
        row.appearMs = now - 1000L;
        row.active = true;
        row.lastActiveIndex = 0;
        row.presence = 1.0F;
        row.contentAlpha = 1.0F;
        row.slide = 0.0F;
        return row;
    }

    private void syncRows(List<Alert> active, long now) {
        Map<Long, Alert> activeById = new HashMap<>();
        for (Alert alert : active) {
            activeById.put(alert.id(), alert);
        }

        Iterator<Row> iterator = rows.iterator();
        while (iterator.hasNext()) {
            Row row = iterator.next();
            if (row.active && !activeById.containsKey(row.id)) {
                row.active = false;
                row.exitStartMs = now;
                row.exitIndex = Math.max(0, row.lastActiveIndex);
            }
            if (!row.active && now - row.exitStartMs >= EXIT_MS) {
                iterator.remove();
            }
        }

        for (int i = 0; i < active.size(); i++) {
            Alert alert = active.get(i);
            Row row = findRow(alert.id());
            if (row == null) {
                row = Row.from(alert, now);
                rows.add(row);
            } else {
                row.active = true;
                row.title = alert.title();
                row.detail = alert.detail();
                row.icon = alert.icon() == null ? ItemStack.EMPTY : alert.icon().copy();
                row.effectSprite = alert.effectSprite();
                row.accentOverrideRgb = alert.accentOverrideRgb();
                row.severity = alert.severity();
                row.createdAtMs = alert.createdAtMs();
                row.expiresAtMs = alert.expiresAtMs();
                row.durationMs = alert.durationMs();
            }
            row.lastActiveIndex = i;
        }
    }

    private Row findRow(long id) {
        for (Row row : rows) {
            if (row.id == id) {
                return row;
            }
        }
        return null;
    }

    private void resetState() {
        rows.clear();
        displayWidth = 0.0F;
        displayHeight = 0.0F;
        displayAlpha = 0.0F;
        lastFrameMs = 0L;
        closing = false;
        closingStartMs = 0L;
        lastSeverity = AlertSeverity.INFO;
    }

    // ---------------------------------------------------------------------------------------------
    // Drawing
    // ---------------------------------------------------------------------------------------------

    private void drawIsland(
            GuiGraphicsExtractor graphics,
            Font font,
            ModConfig cfg,
            float width,
            float height,
            float alpha,
            long now,
            boolean closing
    ) {
        float hs = heightScale(cfg);
        float ts = effectiveTextScale(cfg, width, hs);

        int wi = Math.max(1, Math.round(width));
        int hi = Math.max(1, Math.round(height));

        IslandStyle style = cfg.islandStyle == null ? IslandStyle.CAPSULE : cfg.islandStyle;
        boolean topPanel = style == IslandStyle.TOP_PANEL;

        AlertSeverity topSeverity = rows.isEmpty() ? lastSeverity : topSeverity();
        int accentRgb = rows.isEmpty() ? topSeverity.accentRgb(cfg) : topAccentRgb(cfg);
        boolean critical = topSeverity == AlertSeverity.CRITICAL;
        float pulse = cfg.flashCritical && critical ? 0.72F + 0.28F * (float) Math.sin(now / 140.0) : 1.0F;

        int backgroundRgb = cfg.backgroundColor & 0xFFFFFF;
        float opacity = clamp(cfg.backgroundOpacity / 100.0F);
        int background = argb(alpha * opacity, backgroundRgb);

        int edgeColor;
        if (topPanel) {
            // Light, mostly neutral outer edging with a subtle hint of the alert severity.
            int edgeRgb = blend(0xC9CDD6, accentRgb, 0.22F);
            float edgeStrength = cfg.flashCritical && critical ? 0.62F + 0.28F * pulse : 0.82F;
            edgeColor = argb(alpha * edgeStrength, edgeRgb);
        } else {
            edgeColor = argb(alpha * (cfg.flashCritical && critical ? 0.28F + 0.40F * pulse : 0.34F), accentRgb);
        }

        // Soft layered shadow below the island. No offset upwards, so the top stays flush.
        fillIslandSilhouette(graphics, topPanel, 4.0F, 5.0F, wi - 8.0F, hi, hs, argb(alpha * 0.20F, 0x000000));
        fillIslandSilhouette(graphics, topPanel, 8.0F, 9.0F, wi - 16.0F, hi, hs, argb(alpha * 0.12F, 0x000000));

        if (cfg.showBorder) {
            // Draw the outer silhouette in the edge color, then inset the dark fill by one pixel
            // so the edging wraps the sides/neck/bottom. For TOP_PANEL the background starts at
            // y=0 instead of y=1, covering the top edge so no border line touches the screen top.
            fillIslandSilhouette(graphics, topPanel, 0.0F, 0.0F, wi, hi, hs, edgeColor);
            if (topPanel) {
                fillIslandSilhouette(graphics, true, 1.0F, 0.0F, wi - 2.0F, hi - 1.0F, hs, background);
            } else {
                float inset = 1.0F;
                fillIslandSilhouette(graphics, false, inset, inset, wi - inset * 2.0F, hi - inset * 2.0F, hs, background);
            }
        } else {
            fillIslandSilhouette(graphics, topPanel, 0.0F, 0.0F, wi, hi, hs, background);
        }

        if (closing || rows.isEmpty()) {
            return;
        }

        // Top panel: wide fill right up to the top edge, with a smooth concave neck curving
        // inward to the narrower body below. Capsule: neck = 0 and the body is the full width.
        float neck = topPanel ? Math.min(16.0F * hs, Math.min(wi * 0.22F, hi * 0.45F)) : 0.0F;
        float bodyLeft = neck;
        float bodyWidth = Math.max(1.0F, wi - neck * 2.0F);

        float topExtra = neckAllowance(cfg, hs);
        float revealBase = 24.0F * hs + topExtra;
        float containerContent = smoothStep(clamp((height - revealBase) / (12.0F * hs)));
        float rowH = rowHeight(cfg, width);
        float infoBandBottom = rowH - 5.0F * hs;
        float infoCenter = infoBandBottom / 2.0F;
        float badgeCenterY = infoCenter + 0.5F * hs;
        ContentAlignment alignment = cfg.contentAlignment == null ? ContentAlignment.LEFT : cfg.contentAlignment;
        float sideMargin = 8.0F * hs;
        float badgeArea = cfg.showIcon ? 30.0F * hs : 0.0F;
        float y = topExtra + TOP_PAD * hs;

        for (Row row : rows) {
            if (row.presence <= 0.001F) {
                continue;
            }
            float rowTop = y;
            y += rowH * row.presence;

            float rowAlpha = alpha * containerContent * row.contentAlpha;
            if (rowAlpha <= 0.008F) {
                continue;
            }

            float rowY = rowTop + row.slide;
            int rowAccent = row.accentOverrideRgb >= 0 ? row.accentOverrideRgb : row.severity.accentRgb(cfg);
            float rowPulse = cfg.flashCritical && row.severity == AlertSeverity.CRITICAL
                    ? 0.72F + 0.28F * (float) Math.sin(now / 140.0)
                    : 1.0F;

            // Measure the text first so the icon + text group can be aligned left, centered or right.
            float availableTextDisplay = bodyWidth - sideMargin * 2.0F - badgeArea;
            int maxTextWidth = Math.max(8, (int) Math.floor(availableTextDisplay / ts));
            String title = fit(font, row.title, maxTextWidth);
            String detail = fit(font, row.detail, maxTextWidth);
            float textDisplayWidth = Math.max(font.width(title), font.width(detail)) * ts;
            float groupWidth = badgeArea + textDisplayWidth;
            float groupLeft;
            if (alignment == ContentAlignment.CENTER) {
                groupLeft = bodyLeft + (bodyWidth - groupWidth) / 2.0F;
            } else if (alignment == ContentAlignment.RIGHT) {
                groupLeft = bodyLeft + bodyWidth - sideMargin - groupWidth;
            } else {
                groupLeft = bodyLeft + sideMargin;
            }
            float textXf = groupLeft + badgeArea;

            if (cfg.showIcon) {
                drawBadge(
                        graphics,
                        row.icon,
                        row.effectSprite,
                        groupLeft + 12.0F * hs,
                        rowY + badgeCenterY,
                        rowAlpha,
                        rowAccent,
                        backgroundRgb,
                        rowPulse,
                        hs
                );
            }

            int titleColor = argb(rowAlpha, 0xFFFFFF);
            int detailColor = argb(rowAlpha * 0.97F, blend(rowAccent, 0xFFFFFF, 0.42F));

            float infoCenterY = rowY + infoCenter;
            float titleTop = infoCenterY - 9.5F * ts;

            Matrix3x2fStack pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(textXf, titleTop);
            pose.scale(ts, ts);
            graphics.text(font, title, 0, 0, titleColor, true);
            graphics.text(font, detail, 0, 10, detailColor, true);
            pose.popMatrix();

            if (cfg.showProgressBar) {
                float life = clamp((row.expiresAtMs - now) / (float) Math.max(1L, row.durationMs));
                int barLeft = Math.round(bodyLeft + PROGRESS_MARGIN);
                int barRight = Math.max(barLeft, Math.round(bodyLeft + bodyWidth - PROGRESS_MARGIN));
                float barWidth = barRight - barLeft;
                float barTop = rowY + infoBandBottom;
                float barHeight = 3.0F * hs;
                float barRadius = 1.5F * hs;
                if (barWidth > 0.0F) {
                    fillRoundedRect(graphics, barLeft, barTop, barWidth, barHeight, barRadius, argb(rowAlpha * 0.12F, rowAccent));
                    float filled = barWidth * life;
                    if (filled > 0.0F) {
                        fillRoundedRect(graphics, barLeft, barTop, filled, barHeight, barRadius, argb(rowAlpha * 0.84F * rowPulse, rowAccent));
                    }
                }
            }
        }
    }

    private static void drawBadge(
            GuiGraphicsExtractor graphics,
            ItemStack icon,
            Identifier effectSprite,
            float centerX,
            float centerY,
            float alpha,
            int accentRgb,
            int backgroundRgb,
            float pulse,
            float sizeScale
    ) {
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(centerX, centerY);
        pose.scale(sizeScale, sizeScale);

        // All circles and the icon share the exact continuous centre (0, 0), so every item and
        // effect icon sits dead-center inside its badge.
        fillCircle(graphics, 0.0F, 0.0F, 12.0F, argb(alpha * 0.15F * pulse, accentRgb));
        fillCircle(graphics, 0.0F, 0.0F, 11.0F, argb(alpha * 0.68F * pulse, accentRgb));
        fillCircle(graphics, 0.0F, 0.0F, 10.0F, argb(alpha, blend(accentRgb, backgroundRgb, 0.74F)));

        if (effectSprite != null) {
            // Vanilla 18x18 mob effect sprite from the game's GUI atlas.
            blitEffectSprite(graphics, effectSprite, -9, -9, 18, 18, argb(alpha, 0xFFFFFF));
        } else if (icon != null && !icon.isEmpty()) {
            // Item models are centred on the 16x16 GUI slot, which shares the circle's centre.
            graphics.item(icon, -8, -8);
        }

        pose.popMatrix();
    }

    private AlertSeverity topSeverity() {
        AlertSeverity top = AlertSeverity.INFO;
        for (Row row : rows) {
            top = AlertSeverity.moreSevere(top, row.severity);
        }
        return top;
    }

    /** Accent color for the island rim/edge, honoring a custom color on the top-severity row. */
    private int topAccentRgb(ModConfig cfg) {
        Row best = null;
        AlertSeverity bestSeverity = AlertSeverity.INFO;
        for (Row row : rows) {
            if (best == null || row.severity.ordinal() > bestSeverity.ordinal()) {
                best = row;
                bestSeverity = row.severity;
            }
        }
        if (best != null && best.accentOverrideRgb >= 0) {
            return best.accentOverrideRgb;
        }
        return (best == null ? lastSeverity : bestSeverity).accentRgb(cfg);
    }

    private static String fit(Font font, String text, int maxWidth) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int available = maxWidth - font.width(ellipsis);
        if (available <= 0) {
            return font.plainSubstrByWidth(text, Math.max(0, maxWidth));
        }
        return font.plainSubstrByWidth(text, available).stripTrailing() + ellipsis;
    }

    /** Fill a rounded rectangle using one-pixel scanlines. Coordinates are in unscaled GUI pixels. */
    private static void fillRoundedRect(
            GuiGraphicsExtractor graphics,
            float x,
            float y,
            float width,
            float height,
            float radius,
            int color
    ) {
        int xi = Math.round(x);
        int yi = Math.round(y);
        int wi = Math.round(width);
        int hi = Math.round(height);
        if (wi <= 0 || hi <= 0 || (color >>> 24) == 0) {
            return;
        }
        float r = Math.max(0.0F, Math.min(radius, Math.min(wi, hi) / 2.0F));
        for (int row = 0; row < hi; row++) {
            float py = row + 0.5F;
            float inset = 0.0F;
            if (r > 0.0F) {
                if (py < r) {
                    float dy = r - py;
                    inset = r - (float) Math.sqrt(Math.max(0.0F, r * r - dy * dy));
                } else if (py > hi - r) {
                    float dy = py - (hi - r);
                    inset = r - (float) Math.sqrt(Math.max(0.0F, r * r - dy * dy));
                }
            }
            int cut = (int) Math.ceil(inset);
            int left = xi + cut;
            int right = xi + wi - cut;
            if (right > left) {
                graphics.fill(left, yi + row, right, yi + row + 1, color);
            }
        }
    }

    /** Draw either a rounded capsule or the top-panel silhouette with its concave neck. */
    private static void fillIslandSilhouette(
            GuiGraphicsExtractor graphics,
            boolean topPanel,
            float x,
            float y,
            float width,
            float height,
            float hs,
            int color
    ) {
        if (topPanel) {
            int wi = Math.round(width);
            int hi = Math.round(height);
            float neck = Math.min(16.0F * hs, Math.min(wi * 0.22F, hi * 0.45F));
            float bodyWidth = Math.max(1.0F, wi - neck * 2.0F);
            float bodyHeight = Math.max(1.0F, hi - neck);
            float bottomRadius = Math.min(28.0F * hs, Math.min(bodyWidth * 0.5F, bodyHeight * 0.5F));
            fillNeckIslandShape(graphics, x, y, width, height, neck, bottomRadius, color);
        } else {
            float cornerCap = Math.min(Math.round(width), Math.round(height)) * 0.5F;
            float radius = Math.min(18.0F * hs, cornerCap);
            fillIslandShape(graphics, x, y, width, height, radius, radius, color);
        }
    }

    /**
     * Fill the top-panel silhouette: the black fill spans the full width at the top edge and
     * sweeps inward through a smooth concave quarter-circle neck to the narrower body, whose
     * bottom corners are rounded. Edges are anti-aliased with 4x vertical sub-samples and exact
     * horizontal coverage, so neither the top edge nor the curved neck shows pixel stair-steps.
     */
    private static void fillNeckIslandShape(
            GuiGraphicsExtractor graphics,
            float x,
            float y,
            float width,
            float height,
            float neckRadius,
            float bottomRadius,
            int color
    ) {
        int xi = Math.round(x);
        int yi = Math.round(y);
        int wi = Math.round(width);
        int hi = Math.round(height);
        int baseAlpha = (color >>> 24) & 0xFF;
        if (wi <= 0 || hi <= 0 || baseAlpha == 0) {
            return;
        }
        int rgb = color & 0xFFFFFF;
        float neck = Math.max(0.0F, Math.min(neckRadius, Math.min(wi * 0.45F, hi * 0.45F)));
        float bodyLeft = xi + neck;
        float bodyRight = xi + wi - neck;
        float bodyHeight = Math.max(1.0F, hi - neck);
        float bottomR = Math.max(0.0F, Math.min(bottomRadius, Math.min((wi - neck * 2.0F) * 0.5F, bodyHeight * 0.5F)));

        final int samples = 4;
        float[] xls = new float[samples];
        float[] xrs = new float[samples];

        for (int row = 0; row < hi; row++) {
            float minL = Float.MAX_VALUE;
            float maxL = -Float.MAX_VALUE;
            float minR = Float.MAX_VALUE;
            float maxR = -Float.MAX_VALUE;
            for (int s = 0; s < samples; s++) {
                float localY = row + (s + 0.5F) / samples;
                float xl;
                float xr;
                if (localY < neck) {
                    float dy = neck - localY;
                    // Flare is neck at the very top edge and 0 where it meets the body side.
                    float flare = neck - (float) Math.sqrt(Math.max(0.0F, neck * neck - dy * dy));
                    xl = bodyLeft - flare;
                    xr = bodyRight + flare;
                } else {
                    xl = bodyLeft;
                    xr = bodyRight;
                    if (bottomR > 0.0F && localY > hi - bottomR) {
                        float dy = localY - (hi - bottomR);
                        float inset = bottomR - (float) Math.sqrt(Math.max(0.0F, bottomR * bottomR - dy * dy));
                        xl += inset;
                        xr -= inset;
                    }
                }
                xls[s] = xl;
                xrs[s] = xr;
                minL = Math.min(minL, xl);
                maxL = Math.max(maxL, xl);
                minR = Math.min(minR, xr);
                maxR = Math.max(maxR, xr);
            }

            int yp = yi + row;
            int first = Math.max(xi, (int) Math.floor(minL));
            int last = Math.min(xi + wi, (int) Math.ceil(maxR));
            if (last <= first) {
                continue;
            }
            int fullLeft = clampInt((int) Math.ceil(maxL), first, last);
            int fullRight = clampInt((int) Math.floor(minR), first, last);

            if (fullRight > fullLeft) {
                if (fullLeft > first) {
                    fillEdgeCoverage(graphics, first, fullLeft, yp, xls, xrs, samples, baseAlpha, rgb);
                }
                graphics.fill(fullLeft, yp, fullRight, yp + 1, color);
                if (last > fullRight) {
                    fillEdgeCoverage(graphics, fullRight, last, yp, xls, xrs, samples, baseAlpha, rgb);
                }
            } else {
                fillEdgeCoverage(graphics, first, last, yp, xls, xrs, samples, baseAlpha, rgb);
            }
        }
    }

    /**
     * Fill a rectangle with independent top and bottom corner radii using anti-aliased edges.
     * Four vertical sub-samples plus exact horizontal coverage smooth the curved corners instead
     * of leaving hard staircase pixels. CAPSULE uses equal radii; TOP_PANEL uses a large rounded
     * top and an even larger rounded bottom.
     */
    private static void fillIslandShape(
            GuiGraphicsExtractor graphics,
            float x,
            float y,
            float width,
            float height,
            float topRadius,
            float bottomRadius,
            int color
    ) {
        int xi = Math.round(x);
        int yi = Math.round(y);
        int wi = Math.round(width);
        int hi = Math.round(height);
        int baseAlpha = (color >>> 24) & 0xFF;
        if (wi <= 0 || hi <= 0 || baseAlpha == 0) {
            return;
        }
        int rgb = color & 0xFFFFFF;
        float cornerCap = Math.min(wi, hi) * 0.5F;
        float topR = Math.max(0.0F, Math.min(topRadius, cornerCap));
        float bottomR = Math.max(0.0F, Math.min(bottomRadius, cornerCap));

        final int samples = 4;
        float[] xls = new float[samples];
        float[] xrs = new float[samples];

        for (int row = 0; row < hi; row++) {
            float minL = Float.MAX_VALUE;
            float maxL = -Float.MAX_VALUE;
            float minR = Float.MAX_VALUE;
            float maxR = -Float.MAX_VALUE;
            for (int s = 0; s < samples; s++) {
                float py = row + (s + 0.5F) / samples;
                float inset = 0.0F;
                if (topR > 0.0F && py < topR) {
                    float dy = topR - py;
                    inset = Math.max(inset, topR - (float) Math.sqrt(Math.max(0.0F, topR * topR - dy * dy)));
                }
                if (bottomR > 0.0F && py > hi - bottomR) {
                    float dy = py - (hi - bottomR);
                    inset = Math.max(inset, bottomR - (float) Math.sqrt(Math.max(0.0F, bottomR * bottomR - dy * dy)));
                }
                float xl = xi + inset;
                float xr = xi + wi - inset;
                xls[s] = xl;
                xrs[s] = xr;
                minL = Math.min(minL, xl);
                maxL = Math.max(maxL, xl);
                minR = Math.min(minR, xr);
                maxR = Math.max(maxR, xr);
            }

            int yp = yi + row;
            int first = Math.max(xi, (int) Math.floor(minL));
            int last = Math.min(xi + wi, (int) Math.ceil(maxR));
            if (last <= first) {
                continue;
            }
            int fullLeft = clampInt((int) Math.ceil(maxL), first, last);
            int fullRight = clampInt((int) Math.floor(minR), first, last);

            if (fullRight > fullLeft) {
                if (fullLeft > first) {
                    fillEdgeCoverage(graphics, first, fullLeft, yp, xls, xrs, samples, baseAlpha, rgb);
                }
                graphics.fill(fullLeft, yp, fullRight, yp + 1, color);
                if (last > fullRight) {
                    fillEdgeCoverage(graphics, fullRight, last, yp, xls, xrs, samples, baseAlpha, rgb);
                }
            } else {
                fillEdgeCoverage(graphics, first, last, yp, xls, xrs, samples, baseAlpha, rgb);
            }
        }
    }

    private static void fillEdgeCoverage(
            GuiGraphicsExtractor graphics,
            int fromX,
            int toX,
            int y,
            float[] xls,
            float[] xrs,
            int samples,
            int baseAlpha,
            int rgb
    ) {
        for (int px = fromX; px < toX; px++) {
            float coverage = 0.0F;
            for (int s = 0; s < samples; s++) {
                float overlap = Math.min(px + 1.0F, xrs[s]) - Math.max((float) px, xls[s]);
                if (overlap > 0.0F) {
                    coverage += Math.min(1.0F, overlap);
                }
            }
            coverage /= samples;
            int a = Math.round(baseAlpha * Math.min(1.0F, coverage));
            if (a > 0) {
                graphics.fill(px, y, px + 1, y + 1, (a << 24) | rgb);
            }
        }
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Fill a pixel-perfect circle whose continuous centre is exactly (centerX, centerY).
     * Using pixel centres (px + 0.5) produces an even-diameter, symmetric circle around the
     * shared integer centre of the item slot / effect sprite.
     */
    private static void fillCircle(GuiGraphicsExtractor graphics, float centerX, float centerY, float radius, int color) {
        if (radius <= 0.0F || (color >>> 24) == 0) {
            return;
        }
        float radiusSq = radius * radius;
        int minY = (int) Math.floor(centerY - radius);
        int maxY = (int) Math.ceil(centerY + radius) - 1;
        for (int py = minY; py <= maxY; py++) {
            float dy = (py + 0.5F) - centerY;
            float remaining = radiusSq - dy * dy;
            if (remaining < 0.0F) {
                continue;
            }
            float half = (float) Math.sqrt(remaining);
            int left = (int) Math.ceil(centerX - half - 0.5F);
            int right = (int) Math.floor(centerX + half - 0.5F) + 1;
            if (right > left) {
                graphics.fill(left, py, right, py + 1, color);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Cross-version GUI sprite rendering
    // ---------------------------------------------------------------------------------------------

    private static Method effectSpriteBlitMethod;
    private static Object effectSpritePipeline;
    private static boolean effectSpriteBlitResolved;

    /**
     * Draws a vanilla mob-effect atlas sprite. Minecraft 26.2 and 26.3 changed the render pipeline
     * type passed to blitSprite, and 26.4 introduced GuiPipeline. Resolve the matching method once
     * at runtime so the rest of the renderer stays shared across all supported versions.
     */
    private static void blitEffectSprite(
            GuiGraphicsExtractor graphics,
            Identifier sprite,
            int x,
            int y,
            int width,
            int height,
            int color
    ) {
        if (!effectSpriteBlitResolved) {
            resolveEffectSpriteBlit();
        }
        if (effectSpriteBlitMethod == null) {
            return;
        }
        try {
            effectSpriteBlitMethod.invoke(graphics, effectSpritePipeline, sprite, x, y, width, height, color);
        } catch (ReflectiveOperationException | IllegalArgumentException exception) {
            effectSpriteBlitMethod = null;
            NotifX.LOGGER.warn("NotifX could not draw an effect sprite: {}", exception.toString());
        }
    }

    private static void resolveEffectSpriteBlit() {
        effectSpriteBlitResolved = true;
        try {
            Class<?> pipelineClass;
            Object pipeline;
            try {
                // Minecraft 26.4+
                pipelineClass = Class.forName("net.minecraft.client.gui.GuiPipeline");
                pipeline = pipelineClass.getField("TEXTURED").get(null);
            } catch (ClassNotFoundException ignored) {
                // Minecraft 26.2 and 26.3
                Class<?> pipelines = Class.forName("net.minecraft.client.renderer.RenderPipelines");
                Field field = pipelines.getField("GUI_TEXTURED");
                pipeline = field.get(null);
                pipelineClass = field.getType();
            }
            effectSpritePipeline = pipeline;
            effectSpriteBlitMethod = GuiGraphicsExtractor.class.getMethod(
                    "blitSprite",
                    pipelineClass,
                    Identifier.class,
                    int.class,
                    int.class,
                    int.class,
                    int.class,
                    int.class
            );
        } catch (ReflectiveOperationException exception) {
            effectSpritePipeline = null;
            effectSpriteBlitMethod = null;
            NotifX.LOGGER.warn("NotifX could not resolve the effect sprite renderer: {}", exception.toString());
        }
    }

    private static int argb(float alpha, int rgb) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static int blend(int fromRgb, int toRgb, float t) {
        float clamped = clamp(t);
        int r = Math.round(((fromRgb >> 16) & 0xFF) * (1.0F - clamped) + ((toRgb >> 16) & 0xFF) * clamped);
        int g = Math.round(((fromRgb >> 8) & 0xFF) * (1.0F - clamped) + ((toRgb >> 8) & 0xFF) * clamped);
        int b = Math.round((fromRgb & 0xFF) * (1.0F - clamped) + (toRgb & 0xFF) * clamped);
        return (r << 16) | (g << 8) | b;
    }

    private static float approach(float current, float target, float dt, float tau) {
        float factor = 1.0F - (float) Math.exp(-dt / tau);
        return current + (target - current) * factor;
    }

    private static float smoothStep(float t) {
        float x = clamp(t);
        return x * x * (3.0F - 2.0F * x);
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class Row {
        final long id;
        String title;
        String detail;
        ItemStack icon;
        Identifier effectSprite;
        int accentOverrideRgb = -1;
        AlertSeverity severity;
        long createdAtMs;
        long expiresAtMs;
        long durationMs;
        long appearMs;

        boolean active = true;
        int lastActiveIndex = -1;
        int exitIndex = 0;
        long exitStartMs = 0L;

        float presence = 0.0F;
        float contentAlpha = 0.0F;
        float slide = 0.0F;
        double sortKey = 0.0;

        private Row(long id) {
            this.id = id;
        }

        static Row from(Alert alert, long now) {
            Row row = new Row(alert.id());
            row.title = alert.title();
            row.detail = alert.detail();
            row.icon = alert.icon() == null ? ItemStack.EMPTY : alert.icon().copy();
            row.effectSprite = alert.effectSprite();
            row.accentOverrideRgb = alert.accentOverrideRgb();
            row.severity = alert.severity();
            row.createdAtMs = alert.createdAtMs();
            row.expiresAtMs = alert.expiresAtMs();
            row.durationMs = alert.durationMs();
            row.appearMs = now;
            return row;
        }
    }
}
