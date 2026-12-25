package com.russoviller.cryogenic.client.bridge;

import com.russoviller.cryogenic.client.api.At;
import com.russoviller.cryogenic.client.api.CryoCallback;
import com.russoviller.cryogenic.client.api.CryoHookCallback;
import com.russoviller.cryogenic.client.api.Ref;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The launcher icon at the left of the nick of everyone who plays with Cryogenic Launcher (config "nick=1").
 *
 * <p>There is no server of ours: the game already tells the server which parts of the skin to show (one byte, 7 bits in use) and
 * the server repeats that byte to every player nearby. The free bit says "Cryogenic". The game itself ignores it, so nobody else
 * sees anything different.</p>
 *
 * <p>The icon is a letter of a small font of ours, added to the game as one more resource pack in memory. So the game draws it with
 * the nick: same distance, same walls in front, same shaders.</p>
 */
final class NickIcon {
    static final NickIcon INSTANCE = new NickIcon();

    /** The bit of the skin parts that the game does not use. */
    static final int MARK = 0x80;
    private static final String LETTER = "\ue0c7";
    private static final String FONT = "cryogenic:icon";
    private static final String[] FILES = {"assets/cryogenic/font/icon.json", "assets/cryogenic/textures/font/icon.png"};
    private static final long REMEMBER_MS = 1000L;

    /** Also show the player's own nick in third person. */
    boolean own;
    File dir;
    /** The font is in the game: without it the letter would be an empty box. */
    private volatile boolean fontReady;
    private Object icon;
    private Object last;
    private final Map<Object, long[]> known = new WeakHashMap<Object, long[]>();

    private NickIcon() {}

    void install() {
        hook("net.minecraft.server.packs.repository.PackRepository", "openAllSelected", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) { addFont(ci); }
        });
        //quem usa o Launcher avisa: ClientInformation (1.20.2+) ou direto no pacote (antes)
        hook("net.minecraft.client.Options", "buildPlayerInformation", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                Object marked = marked(ci.getReturnValue());
                if (marked != null) ci.setReturnValue(marked);
            }
        });
        hook("net.minecraft.network.protocol.game.ServerboundClientInformationPacket", "<init>", At.HEAD, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                if (ci.args().length >= 6 && ci.arg(0) instanceof String && ci.arg(4) instanceof Integer) ci.setArg(4, (Integer) ci.arg(4) | MARK);
            }
        });
        //o nick em cima da cabeça: 1.21.2+ pergunta o texto antes; até a 1.21.1 ele vem pronto para desenhar
        hook("net.minecraft.client.renderer.entity.EntityRenderer", "getNameTag", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                Object name = decorated(ci.arg(0), ci.getReturnValue());
                if (name != null) ci.setReturnValue(name);
            }
        });
        hook("net.minecraft.client.renderer.entity.player.PlayerRenderer", "renderNameTag", At.HEAD, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                Object name = decorated(ci.arg(0), ci.arg(1));
                if (name == null) return;
                try { ci.setArg(1, name); } catch (IllegalArgumentException otherMod) { /* um texto próprio de outro mod: fica como ele quis */ }
            }
        });
        if (own) hook("net.minecraft.client.renderer.entity.LivingEntityRenderer", "shouldShowName", At.RETURN, new CryoHookCallback() {
            @Override public void call(CryoCallback ci) {
                if (!Boolean.TRUE.equals(ci.getReturnValue()) && ownNickVisible(ci.arg(0))) ci.setReturnValue(Boolean.TRUE);
            }
        });
    }

    private static void hook(String type, String method, At at, CryoHookCallback cb) {
        Bridge.addHook("bridge", type, method, null, at, cb);
    }

    private static Ref type(String name) {
        return RuntimeImpl.INSTANCE.type(name);
    }

    private static boolean has(String name) {
        return RuntimeImpl.INSTANCE.findClass(name) != null;
    }

    private static Ref minecraft() {
        return RefImpl.ofType(Bridge.minecraftClass != null ? Bridge.minecraftClass : RuntimeImpl.INSTANCE.findClass("net.minecraft.client.Minecraft")).call("getInstance");
    }

    // ------------------------------------------------------------------ a fonte com o ícone

    private void addFont(CryoCallback ci) {
        Object now = ci.getReturnValue();
        if (!(now instanceof List)) return;
        try {
            unpack();
            List<Object> packs = new ArrayList<Object>((List<?>) now);
            packs.add(pack());
            ci.setReturnValue(packs);
            icon = null;
            fontReady = true;
        } catch (Throwable t) {
            fontReady = false;
            Bridge.log("Nick icon not available on this version: " + t);
        }
    }

    private Object pack() {
        if (has("net.minecraft.server.packs.PackLocationInfo")) {
            Ref info = type("net.minecraft.server.packs.PackLocationInfo").create("cryogenic_nick", text("Cryogenic Launcher").raw(),
                type("net.minecraft.server.packs.repository.PackSource").get("BUILT_IN").raw(), Optional.empty());
            return type("net.minecraft.server.packs.PathPackResources").create(info, dir.toPath()).raw();
        }
        if (has("net.minecraft.server.packs.PathPackResources")) return type("net.minecraft.server.packs.PathPackResources").create("cryogenic_nick", dir.toPath(), true).raw();
        return type("net.minecraft.server.packs.FolderPackResources").create(dir).raw();
    }

    private void unpack() throws Exception {
        for (String name : FILES) {
            InputStream in = NickIcon.class.getResourceAsStream("/cryogenic-nick/" + name);
            if (in == null) throw new IllegalStateException(name + " missing");
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            try {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) data.write(buf, 0, n);
            } finally {
                in.close();
            }
            File f = new File(dir, name);
            if (f.length() == data.size() && f.lastModified() > 0L && f.lastModified() >= jarTime()) continue;
            f.getParentFile().mkdirs();
            FileOutputStream out = new FileOutputStream(f);
            try { data.writeTo(out); } finally { out.close(); }
        }
    }

    private static long jarTime() {
        try {
            return new File(NickIcon.class.getProtectionDomain().getCodeSource().getLocation().toURI()).lastModified();
        } catch (Throwable t) {
            return Long.MAX_VALUE;
        }
    }

    // ------------------------------------------------------------------ o texto

    private static Ref text(String s) {
        if (has("net.minecraft.network.chat.TextComponent")) return type("net.minecraft.network.chat.TextComponent").create(s);
        return type("net.minecraft.network.chat.Component").call("literal", s);
    }

    private Object icon() {
        if (icon == null) {
            boolean identifier = has("net.minecraft.resources.Identifier");
            Ref id = type(identifier ? "net.minecraft.resources.Identifier" : "net.minecraft.resources.ResourceLocation").call("tryParse", FONT);
            Ref font = has("net.minecraft.network.chat.FontDescription$Resource") ? type("net.minecraft.network.chat.FontDescription$Resource").create(id) : id;
            icon = text(LETTER).call("setStyle", type("net.minecraft.network.chat.Style").get("EMPTY").call("withFont", font)).raw();
        }
        return icon;
    }

    /** The nick with the icon in front, or null to leave it as it is. */
    private Object decorated(Object entity, Object name) {
        //o jogo tem duas entradas para o mesmo desenho (a de tipo genérico chama a outra)
        if (!fontReady || entity == null || name == null || name == last) return null;
        if (!usesCryogenic(entity)) return null;
        last = text("").call("append", icon()).call("append", name).raw();
        return last;
    }

    // ------------------------------------------------------------------ quem usa o Launcher

    private boolean usesCryogenic(Object entity) {
        long now = System.currentTimeMillis();
        synchronized (known) {
            long[] k = known.get(entity);
            if (k != null && now - k[0] < REMEMBER_MS) return k[1] != 0;
        }
        boolean yes = false;
        try { yes = look(entity); } catch (Throwable t) { if (known.isEmpty()) Bridge.log("Nick icon: could not read a player: " + t); }
        synchronized (known) { known.put(entity, new long[]{now, yes ? 1 : 0}); }
        return yes;
    }

    private static boolean look(Object entity) {
        Ref e = Ref.of(entity);
        if (!e.is("net.minecraft.world.entity.player.Player")) return false;
        Ref minecraft = minecraft();
        if (entity == minecraft.get("player").raw()) return true;
        int parts = e.call("getEntityData").call("get", e.get("DATA_PLAYER_MODE_CUSTOMISATION").raw()).asInt(0);
        if ((parts & MARK) == 0) return false;
        //os NPCs dos servidores costumam vir com todos os bits ligados: eles não são jogadores da lista
        Object uuid = e.call("getUUID").raw();
        if (uuid instanceof UUID && ((UUID) uuid).version() == 2) return false;
        return minecraft.call("getConnection").call("getPlayerInfo", uuid).exists();
    }

    /** ClientInformation is a record: the same values, with our bit. */
    private static Object marked(Object info) {
        if (info == null) return null;
        Ref r = Ref.of(info);
        int parts = r.get("modelCustomisation").asInt(-1);
        if (parts < 0 || (parts & MARK) != 0) return null;
        List<Object> values = new ArrayList<Object>(9);
        for (String f : new String[]{"language", "viewDistance", "chatVisibility", "chatColors", "modelCustomisation", "mainHand", "textFilteringEnabled", "allowsListing", "particleStatus"}) {
            if (f.equals("particleStatus") && !r.has(f)) continue;
            values.add(f.equals("modelCustomisation") ? (Object) (parts | MARK) : r.get(f).raw());
        }
        return RefImpl.ofType(info.getClass()).create(values.toArray()).raw();
    }

    // ------------------------------------------------------------------ o próprio nick

    /** Third person, HUD on, and not the little doll of the inventory. */
    private boolean ownNickVisible(Object entity) {
        if (Bridge.minecraftClass == null) return false;
        Ref minecraft = minecraft();
        if (entity == null || entity != minecraft.get("player").raw()) return false;
        Object camera = minecraft.get("options").call("getCameraType").raw();
        if (!(camera instanceof Enum) || "FIRST_PERSON".equals(((Enum<?>) camera).name())) return false;
        if (Ref.of(entity).call("isInvisible").asBoolean(false)) return false;
        boolean modern = !minecraft.has("screen");
        Ref gui = minecraft.get("gui");
        if (modern ? gui.get("hud").call("isHidden").asBoolean(false) : minecraft.get("options").get("hideGui").asBoolean(false)) return false;
        Ref screen = modern ? gui.call("screen") : minecraft.get("screen");
        return !screen.is("net.minecraft.client.gui.screens.inventory.AbstractContainerScreen");
    }
}
