package ru.swemhm.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.Util;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import ru.swemhm.Network;
import ru.swemhm.Steeds;

import java.util.*;

public class ManagerScreen extends Screen {
    private static final int ROW = 12, TOP = 40;
    private static String breed = "arabian";
    private static ResourceLocation coat;

    private EditBox search;
    private Button summon;
    private Entity preview;
    private final Map<String, String> names = Catalog.breeds();
    private List<ResourceLocation> coats = new ArrayList<>();
    private int breedScroll, coatScroll;
    private float yaw = 135, zoom = 1;

    public ManagerScreen() {
        super(new TextComponent("SWEM Horse Manager"));
    }

    @Override
    protected void init() {
        search = addRenderableWidget(new EditBox(font, 8, 20, 110, 14, new TextComponent("Поиск")));
        search.setResponder(s -> breedScroll = 0);
        int y = height - 24, w = (width - 32) / 3;
        addRenderableWidget(new Button(8, y, w, 20, new TextComponent("Открыть папку ZIP"), b -> {
            Catalog.zipDir().toFile().mkdirs();
            Util.getPlatform().openFile(Catalog.zipDir().toFile());
        }));
        addRenderableWidget(new Button(16 + w, y, w, 20, new TextComponent("Импорт и обновление"),
                b -> Catalog.refresh(() -> minecraft.setScreen(new ManagerScreen()))));
        summon = addRenderableWidget(new Button(24 + 2 * w, y, w, 20, new TextComponent("Призвать"), b -> {
            Network.CHANNEL.sendToServer(new Network.Summon(breed, names.get(breed).replace("* ", ""), coat));
            onClose();
        }));
        select(names.containsKey(breed) ? breed : "arabian");
    }

    private void select(String id) {
        breed = id;
        coats = Catalog.coats(id);
        coatScroll = 0;
        if (!coats.contains(coat)) coat = coats.isEmpty() ? null : coats.get(0);
        preview = Steeds.create(Steeds.entityFor(id), minecraft.level);
        apply();
    }

    private void apply() {
        summon.active = coat != null && preview != null;
        if (summon.active) Steeds.setCoat(preview, coat);
    }

    private List<String> breeds() {
        String q = search.getValue().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        names.forEach((id, name) -> {
            if (id.contains(q) || name.toLowerCase(Locale.ROOT).contains(q)) out.add(id);
        });
        return out;
    }

    private int rows() {
        return Math.max(1, (height - TOP - 56) / ROW);
    }

    private int coatX() {
        return width - 128;
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partial) {
        renderBackground(pose);
        drawCenteredString(pose, font, title, width / 2, 6, 0xFFFFFF);
        List<String> list = breeds();
        for (int i = 0; i < rows() && i + breedScroll < list.size(); i++) {
            String id = list.get(i + breedScroll);
            drawString(pose, font, font.plainSubstrByWidth(names.get(id), 110), 8, TOP + i * ROW,
                    id.equals(breed) ? 0xFFFF55 : 0xCCCCCC);
        }
        drawString(pose, font, "Окрасы: " + coats.size(), coatX(), 24, 0xFFFFFF);
        for (int i = 0; i < rows() && i + coatScroll < coats.size(); i++) {
            ResourceLocation c = coats.get(i + coatScroll);
            String name = c.getPath().substring(breed.length() + 1, c.getPath().length() - 4);
            drawString(pose, font, font.plainSubstrByWidth(name, 120), coatX(), TOP + i * ROW,
                    c.equals(coat) ? 0xFFFF55 : 0xCCCCCC);
        }
        if (preview != null && coat != null) drawPreview(width / 2, height - 60, Math.min(width - 260, height) / 5f * zoom);
        else drawCenteredString(pose, font, preview == null ? "Порода недоступна" : "Нет окрасов", width / 2, height / 2, 0xFF7777);
        if (!Catalog.MESSAGES.isEmpty())
            drawCenteredString(pose, font, font.plainSubstrByWidth(Catalog.MESSAGES.get(
                    (int) (System.currentTimeMillis() / 3000 % Catalog.MESSAGES.size())), width - 16), width / 2, height - 36, 0xAAAAAA);
        super.render(pose, mouseX, mouseY, partial);
    }

    private void drawPreview(int x, int y, float scale) {
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.translate(x, y, 1050);
        view.scale(1, 1, -1);
        RenderSystem.applyModelViewMatrix();
        PoseStack pose = new PoseStack();
        pose.translate(0, 0, 1000);
        pose.scale(scale, scale, scale);
        Quaternion flip = Vector3f.ZP.rotationDegrees(180);
        Quaternion tilt = Vector3f.XP.rotationDegrees(-8);
        flip.mul(tilt);
        pose.mulPose(flip);
        pose.mulPose(Vector3f.YP.rotationDegrees(yaw));
        Lighting.setupForEntityInInventory();
        EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
        tilt.conj();
        dispatcher.overrideCameraOrientation(tilt);
        dispatcher.setRenderShadow(false);
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        try {
            RenderSystem.runAsFancy(() -> dispatcher.render(preview, 0, 0, 0, 0, 1, pose, buffers, 15728880));
        } catch (RuntimeException e) {
            preview = null;
        }
        buffers.endBatch();
        dispatcher.setRenderShadow(true);
        view.popPose();
        RenderSystem.applyModelViewMatrix();
        Lighting.setupFor3DItems();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (y < TOP || y >= TOP + rows() * ROW) return false;
        int row = (int) (y - TOP) / ROW;
        if (x < 120) {
            List<String> list = breeds();
            if (row + breedScroll < list.size()) select(list.get(row + breedScroll));
        } else if (x >= coatX() && row + coatScroll < coats.size()) {
            coat = coats.get(row + coatScroll);
            apply();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (x > 120 && x < coatX()) {
            yaw += (float) dx;
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        int step = (int) -Math.signum(delta);
        if (x < 120) breedScroll = Math.max(0, Math.min(breedScroll + step, breeds().size() - rows()));
        else if (x >= coatX()) coatScroll = Math.max(0, Math.min(coatScroll + step, coats.size() - rows()));
        else zoom = Math.max(0.4f, Math.min(2.5f, zoom - step * 0.1f));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
