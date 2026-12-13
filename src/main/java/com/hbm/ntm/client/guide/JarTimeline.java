package com.hbm.ntm.client.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

import java.util.LinkedHashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Source JarScript/JarScene timing and action contract, independent of the real level. */
public final class JarTimeline {
    public final int sizeX, sizeY, sizeZ;
    public final Map<BlockPos, DisplayBlock> blocks = new LinkedHashMap<>();
    public final Map<BlockPos, JsonObject> tiles = new LinkedHashMap<>();
    public final Map<Integer, Actor> actors = new LinkedHashMap<>();
    private final Map<JsonObject, Actor> actorInstances = new IdentityHashMap<>();
    private final JsonArray scenes;
    private int scene, action, actionStart, ticks;
    private long lastTick, pauseDelta;
    private boolean paused, freeRun;
    private float interpolation;
    private double yaw = -45, pitch = -30, offsetX, offsetY, offsetZ, zoom = 1;
    private double lastYaw = yaw, lastPitch = pitch, lastX, lastY, lastZ, lastZoom = 1;

    public JarTimeline(JsonObject tutorial) {
        JsonArray size = tutorial.getAsJsonArray("world");
        sizeX = size.get(0).getAsInt(); sizeY = size.get(1).getAsInt(); sizeZ = size.get(2).getAsInt();
        scenes = tutorial.getAsJsonArray("scenes");
    }

    public int scene() { return scene; }
    public int sceneCount() { return scenes.size(); }
    public int ticks() { return ticks; }
    public float interpolation() { return interpolation; }
    public boolean paused() { return paused; }
    public double yaw() { return Mth.lerp(interpolation, lastYaw, yaw); }
    public double pitch() { return Mth.lerp(interpolation, lastPitch, pitch); }
    public double offsetX() { return Mth.lerp(interpolation, lastX, offsetX); }
    public double offsetY() { return Mth.lerp(interpolation, lastY, offsetY); }
    public double offsetZ() { return Mth.lerp(interpolation, lastZ, offsetZ); }
    public double zoom() { return Mth.lerp(interpolation, lastZoom, zoom); }

    public void run() {
        if (paused && !freeRun) return;
        long now = Util.getMillis();
        boolean next = false;
        if (lastTick == 0) { lastTick = now; next = true; }
        if (lastTick + 50 < now || freeRun) { lastTick = now; ticks++; next = true; }
        interpolation = scene < scenes.size() ? Mth.clamp((now - lastTick) / 50F, 0F, 1F) : 0;
        if (!next) return;
        lastYaw = yaw; lastPitch = pitch;
        lastX = offsetX; lastY = offsetY; lastZ = offsetZ; lastZoom = zoom;
        if (scene >= scenes.size()) return;
        actors.values().forEach(Actor::update);
        tickScene();
    }

    private void tickScene() {
        JsonArray actions = scenes.get(scene).getAsJsonArray();
        while (action < actions.size()) {
            JsonObject entry = actions.get(action).getAsJsonObject();
            JsonArray args = entry.getAsJsonArray("args");
            String kind = entry.get("kind").getAsString();
            int duration = switch (kind) {
                case "wait" -> args.get(0).getAsInt();
                case "zoom" -> args.get(1).getAsInt();
                case "rotate" -> args.get(2).getAsInt();
                case "offset" -> args.get(3).getAsInt();
                default -> 0;
            };
            act(kind, args, duration);
            if (actionStart + duration > ticks) return;
            action++;
            actionStart = ticks;
        }
        // A scene boundary waits until the next script tick, unlike zero-duration actions.
        scene++;
        action = 0;
        actionStart = ticks;
    }

    private void act(String kind, JsonArray a, int duration) {
        switch (kind) {
            case "wait" -> { }
            case "block" -> {
                BlockPos pos = pos(a);
                if (inBounds(pos)) blocks.put(pos, new DisplayBlock(a.get(3).getAsString(), a.get(4).getAsInt()));
            }
            case "fill" -> {
                BlockPos from = pos(a), to = new BlockPos(a.get(3).getAsInt(), a.get(4).getAsInt(), a.get(5).getAsInt());
                if (!inBounds(from) || !inBounds(to)) throw new IllegalArgumentException("Tutorial fill outside world");
                DisplayBlock block = new DisplayBlock(a.get(6).getAsString(), a.get(7).getAsInt());
                for (BlockPos cell : BlockPos.betweenClosed(from, to)) blocks.put(cell.immutable(), block);
            }
            case "tile" -> {
                BlockPos pos = pos(a);
                if (inBounds(pos)) {
                    if (a.get(3).isJsonNull()) tiles.remove(pos);
                    else tiles.put(pos, a.get(3).getAsJsonObject().deepCopy());
                }
            }
            // Legacy ActionCreateActor owns its actor instance; NBT persists across rewinds.
            case "create" -> {
                Actor actor = actorInstances.computeIfAbsent(a.get(1).getAsJsonObject(), Actor::new);
                actor.createdAt = ticks;
                actors.put(a.get(0).getAsInt(), actor);
            }
            case "remove" -> actors.remove(a.get(0).getAsInt());
            case "update" -> {
                Actor actor = requireActor(a.get(0).getAsInt());
                actor.data.add(a.get(1).getAsString(), a.get(2).deepCopy());
            }
            case "data" -> requireActor(a.get(0).getAsInt()).data = a.get(1).getAsJsonObject().deepCopy();
            case "rotate" -> {
                yaw += a.get(0).getAsDouble() / (duration + 1);
                pitch += a.get(1).getAsDouble() / (duration + 1);
                if (duration == 0) { lastYaw = yaw; lastPitch = pitch; }
            }
            case "offset" -> {
                offsetX += a.get(0).getAsDouble() / (duration + 1);
                offsetY += a.get(1).getAsDouble() / (duration + 1);
                offsetZ += a.get(2).getAsDouble() / (duration + 1);
                if (duration == 0) { lastX = offsetX; lastY = offsetY; lastZ = offsetZ; }
            }
            case "zoom" -> {
                double delta = a.get(0).getAsDouble() / (duration + 1);
                if (duration == 0) lastZoom = zoom = delta;
                else zoom += delta;
            }
            default -> throw new IllegalArgumentException("Unknown legacy jar action: " + kind);
        }
    }

    private Actor requireActor(int id) {
        Actor actor = actors.get(id);
        if (actor == null) throw new IllegalStateException("Missing actor " + id + " in scene " + scene);
        return actor;
    }
    private static BlockPos pos(JsonArray a) { return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()); }
    private boolean inBounds(BlockPos p) { return p.getX() >= 0 && p.getX() < sizeX && p.getY() >= 0 && p.getY() < sizeY && p.getZ() >= 0 && p.getZ() < sizeZ; }

    public void togglePause() {
        if (paused) { lastTick = Util.getMillis() - pauseDelta; paused = false; }
        else { pauseDelta = Util.getMillis() - lastTick; paused = true; }
    }

    public void reset() {
        blocks.clear(); tiles.clear(); actors.clear();
        scene = action = actionStart = ticks = 0;
        lastTick = 0;
        lastX = offsetX = lastY = offsetY = lastZ = offsetZ = 0;
        lastZoom = zoom = 1;
        lastYaw = yaw = -45; lastPitch = pitch = -30;
    }

    public void skip(boolean forward) {
        int target = Mth.clamp(scene + (forward ? 1 : -1), 0, scenes.size());
        reset();
        freeRun = true;
        try {
            int iterations = 0;
            while (scene < target && scene < scenes.size() && iterations < 10_000) { run(); iterations++; }
            // A paused rewind to scene zero has no subsequent tick to create its actors.
            if (iterations > 0 || paused) run();
            if (iterations == 10_000 && scene < target) throw new IllegalStateException("Tutorial exceeds legacy replay limit");
        } finally { freeRun = false; }
    }

    public record DisplayBlock(String id, int meta) { }
    public static final class Actor {
        public final String renderer;
        public final JsonObject definition;
        public JsonObject data;
        private int createdAt;
        public float age(JarTimeline timeline) { return timeline.ticks - createdAt + timeline.interpolation; }
        private Actor(JsonObject source) {
            definition = source.deepCopy();
            renderer = source.get("renderer").getAsString();
            data = source.has("data") ? source.getAsJsonObject("data").deepCopy() : new JsonObject();
        }
        public double number(String key) { JsonElement value = data.get(key); return value == null ? 0 : value.getAsDouble(); }
        public boolean flag(String key) { return data.has(key) && data.get(key).getAsBoolean(); }
        private void update() {
            if (renderer.equals("stirling") || renderer.equals("fensu")) {
                float previous = (float) number("spin");
                float spin = previous + (float) number("speed");
                if (spin >= 360) { previous -= 360; spin -= 360; }
                data.addProperty("lastSpin", previous); data.addProperty("spin", spin);
            } else if (renderer.equals("firebox")) {
                float angle = (float) number("angle");
                data.addProperty("lastAngle", angle);
                float speed = angle / 10F + 3;
                data.addProperty("angle", Mth.clamp(angle + (flag("open") ? speed : -speed), 0F, 135F));
            }
        }
    }
}
