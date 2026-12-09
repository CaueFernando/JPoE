package com.jpoe.game.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.AreaDefinition;
import com.jpoe.game.JpoeGame;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.network.GameSessionServer;
import com.jpoe.network.LanDiscoveryClient;
import com.jpoe.network.LanHostServer;
import com.jpoe.network.LootAllocationMode;
import com.jpoe.service.CharacterSaveService;

import java.io.IOException;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Dark-fantasy LAN Multiplayer Lobby screen for J-Path Of Ednaldo (JPoE):
 * - Left column: Live LAN Chat connected to the active local/remote room
 * - Center column: Real UDP LAN room discovery table (Host | Área | Jogadores | Ping | Status)
 * - Right column: Selected Room details (Party roster, Area, Ping, Loot Mode, Local IP)
 * - Bottom bar: CRIAR SALA (HOST), ENTRAR NA SALA (JOIN), CONEXÃO DIRETA IP, VOLTAR
 */
public class LanLobbyScreen extends ScreenAdapter {

    private final JpoeGame game;
    private final CharacterSaveService.LoadedCharacter loadedCharacter;
    private final SpriteBatch batch;
    private final OrthographicCamera uiCam;
    private final GlyphLayout layout = new GlyphLayout();
    private final LanDiscoveryClient discoveryClient;

    private float stateTime;
    private float chatPollTimer;
    private String localLanIp = "127.0.0.1";

    // Layout rects
    private Rectangle playerCardRect = new Rectangle();
    private Rectangle chatPanelRect = new Rectangle();
    private Rectangle chatInputRect = new Rectangle();
    private Rectangle chatClearBtnRect = new Rectangle();
    private Rectangle chatSendBtnRect = new Rectangle();
    private Rectangle roomsPanelRect = new Rectangle();
    private final List<Rectangle> roomRowRects = new ArrayList<>();
    private Rectangle detailsPanelRect = new Rectangle();
    private Rectangle lootModeBtnRect = new Rectangle();
    private Rectangle hostBtnRect = new Rectangle();
    private Rectangle joinBtnRect = new Rectangle();
    private Rectangle directIpBtnRect = new Rectangle();
    private Rectangle backBtnRect = new Rectangle();

    // Direct IP Modal rects
    private Rectangle modalBoxRect = new Rectangle();
    private Rectangle modalIpInputRect = new Rectangle();
    private Rectangle modalConnectBtnRect = new Rectangle();
    private Rectangle modalCancelBtnRect = new Rectangle();

    // Interactive state
    private List<LanDiscoveryClient.DiscoveredRoom> discoveredRooms = new ArrayList<>();
    private int selectedRoomIndex = -1;
    private LootAllocationMode preferredLootMode = LootAllocationMode.SHORT_ALLOCATION;
    private boolean chatInputFocused = false;
    private boolean directIpModalOpen = false;
    private final StringBuilder chatDraft = new StringBuilder();
    private final StringBuilder directIpDraft = new StringBuilder("127.0.0.1:27420");
    private final List<String> localChatLog = new ArrayList<>();
    private String statusBanner = "Escutando salas na rede local (UDP)...";
    private float statusBannerTimer = 5f;

    public LanLobbyScreen(JpoeGame game, CharacterSaveService.LoadedCharacter loadedCharacter) {
        this.game = game;
        this.loadedCharacter = loadedCharacter;
        this.batch = new SpriteBatch();
        this.uiCam = new OrthographicCamera();
        this.discoveryClient = new LanDiscoveryClient(game.getBalance().getNetwork().getDiscoveryPort());
        try {
            this.localLanIp = InetAddress.getLocalHost().getHostAddress();
        } catch (Exception ignored) {
            this.localLanIp = "127.0.0.1";
        }
        localChatLog.add("Sistema: Bem-vindo ao Lobby LAN de J-Path Of Ednaldo!");
        localChatLog.add("Sistema: Seu IP local é " + localLanIp + " (Porta TCP padrão "
                + game.getBalance().getNetwork().getDefaultPort() + ").");
        localChatLog.add("Sistema: Clique em CRIAR SALA para hospedar ou use CONEXÃO DIRETA IP.");
    }

    @Override
    public void show() {
        uiCam.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        discoveryClient.start();
        refreshSelfHostInList();

        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyTyped(char character) {
                if (directIpModalOpen) {
                    if (character == '\b') {
                        if (!directIpDraft.isEmpty()) directIpDraft.deleteCharAt(directIpDraft.length() - 1);
                        return true;
                    }
                    if ((Character.isDigit(character) || character == '.' || character == ':' || Character.isLetter(character))
                            && directIpDraft.length() < 26) {
                        directIpDraft.append(character);
                        return true;
                    }
                    return false;
                }
                if (chatInputFocused) {
                    if (character == '\b') {
                        if (!chatDraft.isEmpty()) chatDraft.deleteCharAt(chatDraft.length() - 1);
                        return true;
                    }
                    if (character >= 32 && character < 127 && chatDraft.length() < 46) {
                        chatDraft.append(character);
                        return true;
                    }
                }
                return false;
            }
        });
    }

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
    }

    @Override
    public void resize(int width, int height) {
        uiCam.setToOrtho(false, width, height);
    }

    private void showStatus(String msg) {
        this.statusBanner = msg;
        this.statusBannerTimer = 4.5f;
    }

    private void refreshSelfHostInList() {
        LanHostServer srv = game.getActiveLanServer();
        GameSessionServer sess = game.getActiveLanSession();
        discoveryClient.clearSelfHosts();
        if (srv != null && sess != null) {
            GameSessionServer.LanBeacon selfBeacon = new GameSessionServer.LanBeacon(
                    sess.getSessionName(),
                    sess.getCurrentAreaId(),
                    sess.getConnectedPlayerCount(),
                    sess.getMaxPlayers(),
                    sess.getLootAllocationMode(),
                    srv.getPort(),
                    localLanIp
            );
            discoveryClient.registerBeacon(selfBeacon, 1, true, "Hospedando (Você)");
        }
    }

    @Override
    public void render(float delta) {
        stateTime += delta;
        chatPollTimer += delta;
        if (statusBannerTimer > 0f) statusBannerTimer = Math.max(0f, statusBannerTimer - delta);

        if (chatPollTimer >= 1.0f) {
            chatPollTimer = 0f;
            refreshSelfHostInList();
            syncChatWithHost();
        }

        discoveredRooms = discoveryClient.getActiveRooms();
        if (discoveredRooms.isEmpty()) {
            selectedRoomIndex = -1;
        } else if (selectedRoomIndex < 0 || selectedRoomIndex >= discoveredRooms.size()) {
            selectedRoomIndex = 0;
        }

        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        computeLayout(sw, sh);

        float mx = Gdx.input.getX();
        float my = sh - Gdx.input.getY();
        if (handleInput(mx, my)) {
            return;
        }

        Gdx.gl.glClearColor(0.025f, 0.024f, 0.030f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        uiCam.update();
        batch.setProjectionMatrix(uiCam.combined);
        batch.begin();

        GameAssets assets = game.getAssets();
        renderBackdrop(assets, sw, sh);
        renderHeaderAndPlayerCard(assets, sw, sh, mx, my);
        renderChatColumn(assets, mx, my);
        renderRoomsTableColumn(assets, mx, my);
        renderRoomDetailsColumn(assets, mx, my);
        renderBottomButtons(assets, sw, mx, my);
        if (directIpModalOpen) {
            renderDirectIpModal(assets, sw, sh, mx, my);
        }

        batch.end();
    }

    private void syncChatWithHost() {
        LanHostServer host = game.getActiveLanServer();
        if (host != null) {
            List<String> serverLines = host.getChatHistory();
            if (!serverLines.isEmpty()) {
                localChatLog.clear();
                localChatLog.addAll(serverLines);
            }
        }
    }

    private void computeLayout(float sw, float sh) {
        float margin = Math.max(20f, sw * 0.025f);
        float gap = 16f;
        float topY = sh - 172f;
        float bottomY = 128f;
        float bodyH = Math.max(360f, topY - bottomY);

        float chatW = Math.min(315f, sw * 0.23f);
        float detailsW = Math.min(325f, sw * 0.24f);
        float centerW = sw - 2f * margin - chatW - detailsW - 2f * gap;

        playerCardRect.set(sw - margin - 280f, sh - 86f, 280f, 66f);

        chatPanelRect.set(margin, bottomY, chatW, bodyH);
        chatInputRect.set(margin + 12f, bottomY + 52f, chatW - 24f, 34f);
        chatClearBtnRect.set(margin + 12f, bottomY + 12f, (chatW - 32f) * 0.48f, 32f);
        chatSendBtnRect.set(margin + 20f + (chatW - 32f) * 0.48f, bottomY + 12f, (chatW - 32f) * 0.52f, 32f);

        roomsPanelRect.set(margin + chatW + gap, bottomY, centerW, bodyH);
        roomRowRects.clear();
        float rowTop = roomsPanelRect.y + roomsPanelRect.height - 76f;
        int visible = Math.min(7, discoveredRooms.size());
        for (int i = 0; i < visible; i++) {
            roomRowRects.add(new Rectangle(roomsPanelRect.x + 12f, rowTop - (i + 1) * 44f - i * 6f, centerW - 24f, 42f));
        }

        detailsPanelRect.set(roomsPanelRect.x + centerW + gap, bottomY, detailsW, bodyH);
        lootModeBtnRect.set(detailsPanelRect.x + 14f, detailsPanelRect.y + 16f, detailsW - 28f, 34f);

        // Bottom 3 main buttons + VOLTAR below
        float btnW = 248f;
        float btnGap = 16f;
        float rowTotal = btnW * 3f + btnGap * 2f;
        float bx = sw * 0.5f - rowTotal * 0.5f;
        float rowY = 64f;
        hostBtnRect.set(bx, rowY, btnW, 50f);
        joinBtnRect.set(bx + btnW + btnGap, rowY, btnW, 50f);
        directIpBtnRect.set(bx + (btnW + btnGap) * 2f, rowY, btnW, 50f);
        backBtnRect.set(sw * 0.5f - 105f, 16f, 210f, 36f);

        // Direct IP Modal
        float mw = 460f;
        float mh = 210f;
        modalBoxRect.set(sw * 0.5f - mw * 0.5f, sh * 0.5f - mh * 0.5f, mw, mh);
        modalIpInputRect.set(modalBoxRect.x + 24f, modalBoxRect.y + 84f, mw - 48f, 40f);
        modalConnectBtnRect.set(modalBoxRect.x + 24f, modalBoxRect.y + 22f, (mw - 60f) * 0.55f, 40f);
        modalCancelBtnRect.set(modalBoxRect.x + 36f + (mw - 60f) * 0.55f, modalBoxRect.y + 22f, (mw - 60f) * 0.45f, 40f);
    }

    /** Returns true if a screen transition occurred so render() exits cleanly before touching disposed Batch. */
    private boolean handleInput(float mx, float my) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (directIpModalOpen) {
                directIpModalOpen = false;
                return false;
            } else {
                game.returnToTitle();
                return true;
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            if (directIpModalOpen) {
                executeDirectIpConnect();
                return false;
            }
            if (chatInputFocused && !chatDraft.isEmpty()) {
                sendChatDraft();
                return false;
            }
        }
        if (!Gdx.input.justTouched()) return false;

        if (directIpModalOpen) {
            if (modalConnectBtnRect.contains(mx, my)) {
                executeDirectIpConnect();
            } else if (modalCancelBtnRect.contains(mx, my) || !modalBoxRect.contains(mx, my)) {
                directIpModalOpen = false;
            }
            return false;
        }

        if (playerCardRect.contains(mx, my) || backBtnRect.contains(mx, my)) {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
            game.returnToTitle();
            return true;
        }

        // Chat interactions
        chatInputFocused = chatInputRect.contains(mx, my);
        if (chatSendBtnRect.contains(mx, my)) {
            sendChatDraft();
            return false;
        }
        if (chatClearBtnRect.contains(mx, my)) {
            localChatLog.clear();
            localChatLog.add("Sistema: Chat limpo.");
            return false;
        }

        // Room row clicks
        for (int i = 0; i < roomRowRects.size(); i++) {
            if (roomRowRects.get(i).contains(mx, my)) {
                selectedRoomIndex = i;
                game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
                return false;
            }
        }

        // Cycle Loot Allocation mode
        if (lootModeBtnRect.contains(mx, my)) {
            LootAllocationMode[] vals = LootAllocationMode.values();
            preferredLootMode = vals[(preferredLootMode.ordinal() + 1) % vals.length];
            if (game.getActiveLanSession() != null) {
                game.getActiveLanSession().setLootAllocationMode(preferredLootMode);
                refreshSelfHostInList();
            }
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
            showStatus("Distribuição de Loot: " + preferredLootMode.name().replace('_', ' '));
            return false;
        }

        // Bottom actions
        if (hostBtnRect.contains(mx, my)) {
            return handleHostButton();
        } else if (joinBtnRect.contains(mx, my)) {
            return handleJoinButton();
        } else if (directIpBtnRect.contains(mx, my)) {
            directIpModalOpen = true;
            chatInputFocused = false;
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
        }
        return false;
    }

    private void sendChatDraft() {
        String msg = chatDraft.toString().trim();
        if (msg.isEmpty()) return;
        chatDraft.setLength(0);
        String sender = game.getActiveCharacterName();

        if (game.getActiveLanServer() != null) {
            game.getActiveLanServer().postChatMessage(sender, msg);
            syncChatWithHost();
        } else if (selectedRoomIndex >= 0 && selectedRoomIndex < discoveredRooms.size()) {
            var room = discoveredRooms.get(selectedRoomIndex);
            try {
                LanHostServer.sendSingleCommand(room.beacon().hostAddress(), room.beacon().tcpPort(),
                        "CHAT|" + sender + "|" + msg, 700);
            } catch (IOException ignored) {
            }
            localChatLog.add(sender + ": " + msg);
        } else {
            localChatLog.add(sender + ": " + msg);
        }
        while (localChatLog.size() > 14) localChatLog.remove(0);
    }

    private boolean handleHostButton() {
        if (game.getActiveLanServer() != null) {
            // Already hosting -> launch directly into 3D world as Host!
            game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.6f);
            game.launchInLanSession3D(loadedCharacter,
                    "LAN HOST :" + game.getActiveLanServer().getPort() + " (" + game.getActiveLanSession().getSessionName() + ")");
            return true;
        }
        try {
            String roomName = game.getActiveCharacterName().toUpperCase();
            LanHostServer srv = game.startLanHostRoom(roomName, preferredLootMode,
                    loadedCharacter != null ? loadedCharacter.player() : null);
            refreshSelfHostInList();
            syncChatWithHost();
            game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.55f);
            showStatus("Sala hospedada em " + localLanIp + ":" + srv.getPort() + "! Clique novamente para ENTRAR.");
        } catch (IOException e) {
            showStatus("Erro ao abrir porta LAN: " + e.getMessage());
        }
        return false;
    }

    private boolean handleJoinButton() {
        if (selectedRoomIndex < 0 || selectedRoomIndex >= discoveredRooms.size()) {
            showStatus("Selecione uma sala na tabela ou use CONEXÃO DIRETA IP!");
            return false;
        }
        var room = discoveredRooms.get(selectedRoomIndex);
        if (room.localSelfHost()) {
            return handleHostButton();
        }
        Optional<LanDiscoveryClient.DiscoveredRoom> verified =
                discoveryClient.probeDirectIp(room.beacon().hostAddress(), room.beacon().tcpPort(), 1000);
        if (verified.isEmpty()) {
            showStatus("Sala " + room.beacon().sessionName() + " não respondeu em "
                    + room.beacon().hostAddress() + ":" + room.beacon().tcpPort());
            return false;
        }
        game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.6f);
        game.launchInLanSession3D(loadedCharacter,
                "LAN CLIENT -> " + room.beacon().sessionName() + " (" + room.beacon().hostAddress() + ":" + room.beacon().tcpPort() + ")");
        return true;
    }

    private void executeDirectIpConnect() {
        String raw = directIpDraft.toString().trim();
        if (raw.isEmpty()) return;
        String ip = raw;
        int port = game.getBalance().getNetwork().getDefaultPort();
        int colon = raw.lastIndexOf(':');
        if (colon > 0 && colon < raw.length() - 1) {
            ip = raw.substring(0, colon).trim();
            try {
                port = Integer.parseInt(raw.substring(colon + 1).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        Optional<LanDiscoveryClient.DiscoveredRoom> found = discoveryClient.probeDirectIp(ip, port, 1200);
        directIpModalOpen = false;
        if (found.isPresent()) {
            var room = found.get();
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootRare(), 0.6f);
            showStatus("Host encontrado: " + room.beacon().sessionName() + " (" + room.pingMs() + "ms)! Clique ENTRAR NA SALA.");
            localChatLog.add("Sistema: Host " + room.beacon().sessionName() + " descoberto via IP (" + room.pingMs() + "ms).");
        } else {
            showStatus("Nenhum servidor JPoE respondeu em " + ip + ":" + port + ".");
            localChatLog.add("Sistema: Sem resposta em " + ip + ":" + port + ".");
        }
    }

    private void renderBackdrop(GameAssets assets, float sw, float sh) {
        Texture bg = assets.getLanLobbyBgTex();
        batch.setColor(0.92f, 0.90f, 0.88f, 1f);
        drawCover(bg, sw, sh);

        // Dark cathedral center contrast vignette
        batch.setColor(0.02f, 0.02f, 0.028f, 0.42f);
        batch.draw(assets.getWhitePixel(), 0, 0, sw, sh);

        // Flickering torchlight glow on left & right stone pillars
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float flick = 0.84f + 0.16f * MathUtils.sin(stateTime * 7.1f);
        batch.setColor(1f, 0.44f, 0.12f, 0.24f * flick);
        batch.draw(assets.getSoftGlowTex(), sw * 0.14f - 170f, sh * 0.50f - 170f, 340f, 340f);
        batch.draw(assets.getSoftGlowTex(), sw * 0.86f - 170f, sh * 0.50f - 170f, 340f, 340f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    private void renderHeaderAndPlayerCard(GameAssets assets, float sw, float sh, float mx, float my) {
        Texture logo = assets.getTitleLogoTex();
        float logoH = Math.min(130f, sh * 0.155f);
        float aspect = (float) logo.getWidth() / Math.max(1, logo.getHeight());
        float logoW = logoH * aspect;
        batch.setColor(Color.WHITE);
        batch.draw(logo, sw * 0.5f - logoW * 0.5f, sh - logoH - 4f, logoW, logoH);

        // Stone banner: LAN MULTIPLAYER LOBBY
        float banW = 360f;
        float banH = 28f;
        float banX = sw * 0.5f - banW * 0.5f;
        float banY = sh - logoH - 30f;
        drawBox(assets, banX, banY, banW, banH,
                new Color(0.06f, 0.055f, 0.052f, 0.94f), new Color(0.72f, 0.58f, 0.30f, 0.96f));
        drawCentered(assets.getUiFont(), "LAN MULTIPLAYER LOBBY", sw * 0.5f, banY + 21f, new Color(0.96f, 0.86f, 0.56f, 1f));

        // Top-right Active Player Profile Card (matching Image 1!)
        boolean hovCard = playerCardRect.contains(mx, my);
        drawBox(assets, playerCardRect.x, playerCardRect.y, playerCardRect.width, playerCardRect.height,
                hovCard ? new Color(0.14f, 0.11f, 0.08f, 0.96f) : new Color(0.065f, 0.06f, 0.062f, 0.94f),
                hovCard ? new Color(1f, 0.84f, 0.42f, 1f) : new Color(0.60f, 0.48f, 0.28f, 0.95f));
        float avSz = 48f;
        drawBox(assets, playerCardRect.x + 9f, playerCardRect.y + 9f, avSz, avSz,
                new Color(0.03f, 0.03f, 0.04f, 1f), new Color(0.72f, 0.58f, 0.30f, 1f));
        batch.setColor(Color.WHITE);
        batch.draw(assets.getClassPortrait(game.getActiveCharacterClass()), playerCardRect.x + 11f, playerCardRect.y + 11f, avSz - 4f, avSz - 4f);

        assets.getUiFont().setColor(new Color(0.98f, 0.88f, 0.62f, 1f));
        assets.getUiFont().draw(batch, "Jogador: " + game.getActiveCharacterName(), playerCardRect.x + 66f, playerCardRect.y + 52f);
        assets.getSmallFont().setColor(0.80f, 0.78f, 0.72f, 1f);
        assets.getSmallFont().draw(batch, game.getActiveCharacterClass().getDisplayName()
                + "  Nível " + game.getActiveCharacterLevel() + "  [Trocar]", playerCardRect.x + 66f, playerCardRect.y + 27f);
    }

    private void renderChatColumn(GameAssets assets, float mx, float my) {
        drawPanelFrame(assets, chatPanelRect.x, chatPanelRect.y, chatPanelRect.width, chatPanelRect.height, "LAN CHAT");

        BitmapFont small = assets.getSmallFont();
        float cy = chatPanelRect.y + chatPanelRect.height - 52f;
        int start = Math.max(0, localChatLog.size() - 12);
        for (int i = start; i < localChatLog.size(); i++) {
            String line = localChatLog.get(i);
            Color c = line.startsWith("Sistema:") ? new Color(0.92f, 0.78f, 0.44f, 0.96f) : new Color(0.88f, 0.86f, 0.82f, 1f);
            cy = drawWrappedLine(small, line, chatPanelRect.x + 12f, cy, chatPanelRect.width - 24f, c) - 4f;
            if (cy < chatInputRect.y + chatInputRect.height + 12f) break;
        }

        // Chat text input
        drawBox(assets, chatInputRect.x, chatInputRect.y, chatInputRect.width, chatInputRect.height,
                chatInputFocused ? new Color(0.12f, 0.10f, 0.08f, 0.98f) : new Color(0.06f, 0.058f, 0.064f, 0.94f),
                chatInputFocused ? new Color(0.98f, 0.82f, 0.38f, 1f) : new Color(0.46f, 0.38f, 0.25f, 0.90f));
        String cur = (chatInputFocused && ((int) (stateTime * 2f) % 2 == 0)) ? "_" : "";
        String shown = chatDraft.isEmpty() && !chatInputFocused ? "Clique para digitar no chat LAN..." : (chatDraft.toString() + cur);
        small.setColor(chatDraft.isEmpty() && !chatInputFocused ? new Color(0.54f, 0.52f, 0.48f, 0.85f) : Color.WHITE);
        small.draw(batch, shown, chatInputRect.x + 8f, chatInputRect.y + 22f);

        // LIMPAR & ENVIAR buttons
        boolean hClr = chatClearBtnRect.contains(mx, my);
        drawBox(assets, chatClearBtnRect.x, chatClearBtnRect.y, chatClearBtnRect.width, chatClearBtnRect.height,
                hClr ? new Color(0.18f, 0.15f, 0.12f, 0.96f) : new Color(0.09f, 0.085f, 0.09f, 0.94f),
                hClr ? new Color(0.92f, 0.78f, 0.44f, 1f) : new Color(0.48f, 0.40f, 0.26f, 0.90f));
        drawCentered(small, "LIMPAR", chatClearBtnRect.x + chatClearBtnRect.width * 0.5f, chatClearBtnRect.y + 21f, Color.WHITE);

        boolean hSend = chatSendBtnRect.contains(mx, my);
        drawBox(assets, chatSendBtnRect.x, chatSendBtnRect.y, chatSendBtnRect.width, chatSendBtnRect.height,
                hSend ? new Color(0.32f, 0.20f, 0.08f, 0.96f) : new Color(0.16f, 0.11f, 0.06f, 0.94f),
                hSend ? new Color(1f, 0.86f, 0.42f, 1f) : new Color(0.68f, 0.54f, 0.28f, 0.95f));
        drawCentered(small, "ENVIAR", chatSendBtnRect.x + chatSendBtnRect.width * 0.5f, chatSendBtnRect.y + 21f, new Color(1f, 0.92f, 0.70f, 1f));
    }

    private void renderRoomsTableColumn(GameAssets assets, float mx, float my) {
        drawPanelFrame(assets, roomsPanelRect.x, roomsPanelRect.y, roomsPanelRect.width, roomsPanelRect.height,
                "SALAS NA REDE LOCAL  (LAN GAMES FOUND)");

        BitmapFont small = assets.getSmallFont();
        float rx = roomsPanelRect.x + 14f;
        float rw = roomsPanelRect.width - 28f;
        float hdrY = roomsPanelRect.y + roomsPanelRect.height - 54f;

        // Table Header columns (Host | Área | Jogadores | Ping | Status)
        float cHost = rx + 8f;
        float cArea = rx + rw * 0.27f;
        float cPlayers = rx + rw * 0.58f;
        float cPing = rx + rw * 0.72f;
        float cStatus = rx + rw * 0.82f;

        small.setColor(0.86f, 0.76f, 0.52f, 1f);
        small.draw(batch, "Host", cHost, hdrY);
        small.draw(batch, "Área / Mapa", cArea, hdrY);
        small.draw(batch, "Jogadores", cPlayers, hdrY);
        small.draw(batch, "Ping", cPing, hdrY);
        small.draw(batch, "Status", cStatus, hdrY);

        batch.setColor(0.55f, 0.45f, 0.26f, 0.75f);
        batch.draw(assets.getWhitePixel(), rx, hdrY - 14f, rw, 1.2f);
        batch.setColor(Color.WHITE);

        if (discoveredRooms.isEmpty()) {
            drawCentered(assets.getUiFont(), "Nenhuma sala LAN encontrada ainda",
                    roomsPanelRect.x + roomsPanelRect.width * 0.5f, roomsPanelRect.y + roomsPanelRect.height * 0.54f,
                    new Color(0.86f, 0.80f, 0.66f, 0.95f));
            drawCentered(small, "Clique em CRIAR SALA (HOST GAME) para abrir uma sala na rede local",
                    roomsPanelRect.x + roomsPanelRect.width * 0.5f, roomsPanelRect.y + roomsPanelRect.height * 0.45f,
                    new Color(0.68f, 0.66f, 0.62f, 0.90f));
            drawCentered(small, "ou use CONEXÃO DIRETA IP para conectar pelo endereço do Host.",
                    roomsPanelRect.x + roomsPanelRect.width * 0.5f, roomsPanelRect.y + roomsPanelRect.height * 0.39f,
                    new Color(0.68f, 0.66f, 0.62f, 0.90f));
        } else {
            for (int i = 0; i < roomRowRects.size(); i++) {
                var room = discoveredRooms.get(i);
                var b = room.beacon();
                Rectangle r = roomRowRects.get(i);
                boolean sel = (i == selectedRoomIndex);
                boolean hov = r.contains(mx, my);

                drawBox(assets, r.x, r.y, r.width, r.height,
                        sel ? new Color(0.28f, 0.18f, 0.07f, 0.96f) : (hov ? new Color(0.14f, 0.13f, 0.14f, 0.92f) : new Color(0.07f, 0.068f, 0.074f, 0.90f)),
                        sel ? new Color(1f, 0.84f, 0.38f, 1f) : new Color(0.38f, 0.33f, 0.24f, 0.82f));

                AreaDefinition area = game.getProgressionService().getArea(b.areaId());
                String areaLabel = area != null ? area.getName() : b.areaId();
                if (areaLabel.length() > 22) areaLabel = areaLabel.substring(0, 20) + "..";

                float textY = r.y + 27f;
                small.setColor(sel ? new Color(1f, 0.94f, 0.70f, 1f) : Color.WHITE);
                small.draw(batch, b.sessionName(), cHost, textY);
                small.setColor(0.84f, 0.82f, 0.76f, 1f);
                small.draw(batch, areaLabel, cArea, textY);
                small.setColor(0.56f, 0.92f, 0.78f, 1f);
                small.draw(batch, b.players() + "/" + b.maxPlayers(), cPlayers + 14f, textY);
                small.setColor(room.pingMs() <= 15 ? new Color(0.42f, 0.96f, 0.56f, 1f) : new Color(0.98f, 0.82f, 0.38f, 1f));
                small.draw(batch, room.pingMs() + "ms", cPing, textY);
                small.setColor(room.localSelfHost() ? new Color(0.98f, 0.84f, 0.40f, 1f) : new Color(0.76f, 0.84f, 0.94f, 1f));
                small.draw(batch, room.statusText(), cStatus, textY);
            }
        }

        // Bottom live status notice inside center panel
        if (!statusBanner.isEmpty()) {
            drawBox(assets, roomsPanelRect.x + 12f, roomsPanelRect.y + 12f, roomsPanelRect.width - 24f, 32f,
                    new Color(0.05f, 0.055f, 0.068f, 0.95f), new Color(0.46f, 0.42f, 0.30f, 0.85f));
            drawCentered(small, statusBanner, roomsPanelRect.x + roomsPanelRect.width * 0.5f, roomsPanelRect.y + 33f,
                    new Color(0.92f, 0.86f, 0.64f, 1f));
        }
    }

    private void renderRoomDetailsColumn(GameAssets assets, float mx, float my) {
        LanDiscoveryClient.DiscoveredRoom selRoom = (selectedRoomIndex >= 0 && selectedRoomIndex < discoveredRooms.size())
                ? discoveredRooms.get(selectedRoomIndex)
                : null;
        String title = selRoom != null ? ("SALA: " + selRoom.beacon().sessionName().toUpperCase()) : "DETALHES DA SALA";
        drawPanelFrame(assets, detailsPanelRect.x, detailsPanelRect.y, detailsPanelRect.width, detailsPanelRect.height, title);

        BitmapFont small = assets.getSmallFont();
        float dx = detailsPanelRect.x + 16f;
        float cy = detailsPanelRect.y + detailsPanelRect.height - 54f;

        if (selRoom == null) {
            small.setColor(0.84f, 0.78f, 0.62f, 1f);
            small.draw(batch, "Nenhuma sala selecionada.", dx, cy);
            cy -= 28f;
            small.setColor(0.74f, 0.74f, 0.72f, 1f);
            small.draw(batch, "Seu IP Local: " + localLanIp, dx, cy);
            cy -= 22f;
            small.draw(batch, "Porta TCP: " + game.getBalance().getNetwork().getDefaultPort(), dx, cy);
            cy -= 22f;
            small.draw(batch, "Limite Co-op: até " + game.getBalance().getNetwork().getMaxPlayers() + " jogadores", dx, cy);
            cy -= 32f;
            small.setColor(0.62f, 0.88f, 0.96f, 1f);
            small.draw(batch, "Recursos LAN ativos:", dx, cy);
            cy -= 22f;
            small.setColor(0.78f, 0.80f, 0.76f, 1f);
            small.draw(batch, "• Auras compartilhadas por área", dx, cy);
            cy -= 20f;
            small.draw(batch, "• Troca atômica anti-duplicação", dx, cy);
            cy -= 20f;
            small.draw(batch, "• Dificuldade escalada por grupo", dx, cy);
        } else {
            var b = selRoom.beacon();
            AreaDefinition area = game.getProgressionService().getArea(b.areaId());

            small.setColor(0.95f, 0.84f, 0.50f, 1f);
            small.draw(batch, "JOGADORES NA SALA (" + b.players() + "/" + b.maxPlayers() + "):", dx, cy);
            cy -= 28f;

            if (selRoom.localSelfHost() && game.getActiveLanSession() != null) {
                for (var m : game.getActiveLanSession().getMembers()) {
                    drawBox(assets, dx, cy - 18f, detailsPanelRect.width - 32f, 32f,
                            new Color(0.08f, 0.075f, 0.08f, 0.94f), new Color(0.46f, 0.38f, 0.24f, 0.90f));
                    small.setColor(Color.WHITE);
                    small.draw(batch, m.characterName() + "  (Lv " + m.player().getLevel() + " " + m.characterClass().getDisplayName() + ")",
                            dx + 10f, cy + 2f);
                    cy -= 38f;
                }
            } else {
                drawBox(assets, dx, cy - 18f, detailsPanelRect.width - 32f, 32f,
                        new Color(0.08f, 0.075f, 0.08f, 0.94f), new Color(0.46f, 0.38f, 0.24f, 0.90f));
                small.setColor(Color.WHITE);
                small.draw(batch, "Host: " + b.sessionName() + "  (" + b.players() + " conectado(s))", dx + 10f, cy + 2f);
                cy -= 38f;
            }

            cy -= 8f;
            small.setColor(0.95f, 0.84f, 0.50f, 1f);
            small.draw(batch, "INFORMAÇÕES DA INSTÂNCIA:", dx, cy);
            cy -= 22f;
            small.setColor(0.84f, 0.82f, 0.76f, 1f);
            small.draw(batch, "Área: " + (area != null ? area.getName() : b.areaId()), dx, cy);
            cy -= 20f;
            small.draw(batch, "Endereço: " + b.hostAddress() + ":" + b.tcpPort(), dx, cy);
            cy -= 20f;
            small.draw(batch, "Ping: " + selRoom.pingMs() + "ms  |  Status: " + selRoom.statusText(), dx, cy);
            cy -= 20f;
            small.setColor(0.56f, 0.94f, 0.82f, 1f);
            small.draw(batch, "Loot: " + b.lootMode().name().replace('_', ' '), dx, cy);
            cy -= 26f;
            small.setColor(0.76f, 0.80f, 0.84f, 1f);
            small.draw(batch, "• Auras compartilhadas no grupo", dx, cy);
            cy -= 19f;
            small.draw(batch, "• Save local seguro ao desconectar", dx, cy);
        }

        // Clickable Loot Allocation Mode toggle button at bottom of Details panel
        boolean hovLoot = lootModeBtnRect.contains(mx, my);
        drawBox(assets, lootModeBtnRect.x, lootModeBtnRect.y, lootModeBtnRect.width, lootModeBtnRect.height,
                hovLoot ? new Color(0.24f, 0.16f, 0.07f, 0.96f) : new Color(0.09f, 0.085f, 0.09f, 0.94f),
                hovLoot ? new Color(0.98f, 0.82f, 0.40f, 1f) : new Color(0.50f, 0.42f, 0.26f, 0.90f));
        drawCentered(small, "LOOT: " + preferredLootMode.name().replace('_', ' '),
                lootModeBtnRect.x + lootModeBtnRect.width * 0.5f, lootModeBtnRect.y + 22f, new Color(0.96f, 0.86f, 0.56f, 1f));
    }

    private void renderBottomButtons(GameAssets assets, float sw, float mx, float my) {
        boolean isHosting = game.getActiveLanServer() != null;

        // 1. CRIAR SALA (HOST GAME) / INICIAR COMO HOST
        boolean hHost = hostBtnRect.contains(mx, my);
        drawActionButton(assets, hostBtnRect,
                isHosting ? "ENTRAR COMO HOST (3D)" : "CRIAR SALA",
                isHosting ? ("PORTA :" + game.getActiveLanServer().getPort() + " ATIVA") : "(HOST GAME)",
                hHost, new Color(0.32f, 0.18f, 0.07f, 0.96f), new Color(0.16f, 0.10f, 0.06f, 0.94f),
                new Color(0.98f, 0.84f, 0.44f, 1f));

        // 2. ENTRAR NA SALA (JOIN)
        boolean hJoin = joinBtnRect.contains(mx, my);
        drawActionButton(assets, joinBtnRect,
                "ENTRAR NA SALA",
                "(JOIN)",
                hJoin, new Color(0.38f, 0.20f, 0.07f, 0.96f), new Color(0.22f, 0.12f, 0.05f, 0.94f),
                new Color(1f, 0.88f, 0.48f, 1f));

        // 3. CONEXÃO DIRETA IP (DIRECT IP)
        boolean hIp = directIpBtnRect.contains(mx, my);
        drawActionButton(assets, directIpBtnRect,
                "CONEXÃO DIRETA IP",
                "(DIRECT IP)",
                hIp, new Color(0.14f, 0.22f, 0.34f, 0.96f), new Color(0.08f, 0.12f, 0.18f, 0.94f),
                new Color(0.62f, 0.86f, 1.0f, 1f));

        // 4. VOLTAR
        boolean hBack = backBtnRect.contains(mx, my);
        drawBox(assets, backBtnRect.x, backBtnRect.y, backBtnRect.width, backBtnRect.height,
                hBack ? new Color(0.22f, 0.16f, 0.12f, 0.96f) : new Color(0.09f, 0.085f, 0.09f, 0.94f),
                hBack ? new Color(0.98f, 0.84f, 0.48f, 1f) : new Color(0.55f, 0.45f, 0.28f, 0.92f));
        drawCentered(assets.getUiFont(), "VOLTAR", backBtnRect.x + backBtnRect.width * 0.5f, backBtnRect.y + 25f,
                hBack ? Color.WHITE : new Color(0.92f, 0.86f, 0.72f, 1f));
    }

    private void renderDirectIpModal(GameAssets assets, float sw, float sh, float mx, float my) {
        batch.setColor(0f, 0f, 0f, 0.68f);
        batch.draw(assets.getWhitePixel(), 0, 0, sw, sh);
        batch.setColor(Color.WHITE);

        drawPanelFrame(assets, modalBoxRect.x, modalBoxRect.y, modalBoxRect.width, modalBoxRect.height,
                "CONEXÃO DIRETA POR IP (LAN)");

        assets.getSmallFont().setColor(0.84f, 0.80f, 0.72f, 1f);
        assets.getSmallFont().draw(batch, "Digite o IP e Porta do Host (ex: 192.168.0.15:27420):",
                modalBoxRect.x + 24f, modalIpInputRect.y + modalIpInputRect.height + 20f);

        drawBox(assets, modalIpInputRect.x, modalIpInputRect.y, modalIpInputRect.width, modalIpInputRect.height,
                new Color(0.11f, 0.10f, 0.09f, 0.98f), new Color(0.98f, 0.82f, 0.40f, 1f));
        String cur = ((int) (stateTime * 2f) % 2 == 0) ? "_" : "";
        assets.getUiFont().setColor(Color.WHITE);
        assets.getUiFont().draw(batch, directIpDraft.toString() + cur, modalIpInputRect.x + 12f, modalIpInputRect.y + 28f);

        boolean hConn = modalConnectBtnRect.contains(mx, my);
        drawBox(assets, modalConnectBtnRect.x, modalConnectBtnRect.y, modalConnectBtnRect.width, modalConnectBtnRect.height,
                hConn ? new Color(0.32f, 0.20f, 0.08f, 0.98f) : new Color(0.18f, 0.12f, 0.06f, 0.96f),
                hConn ? Color.WHITE : new Color(1f, 0.86f, 0.44f, 1f));
        drawCentered(assets.getUiFont(), "SONDAR / CONECTAR",
                modalConnectBtnRect.x + modalConnectBtnRect.width * 0.5f, modalConnectBtnRect.y + 27f, Color.WHITE);

        boolean hCancel = modalCancelBtnRect.contains(mx, my);
        drawBox(assets, modalCancelBtnRect.x, modalCancelBtnRect.y, modalCancelBtnRect.width, modalCancelBtnRect.height,
                hCancel ? new Color(0.28f, 0.12f, 0.12f, 0.96f) : new Color(0.12f, 0.09f, 0.09f, 0.94f),
                hCancel ? new Color(1f, 0.54f, 0.50f, 1f) : new Color(0.54f, 0.36f, 0.32f, 0.92f));
        drawCentered(assets.getUiFont(), "CANCELAR",
                modalCancelBtnRect.x + modalCancelBtnRect.width * 0.5f, modalCancelBtnRect.y + 27f, new Color(1f, 0.82f, 0.78f, 1f));
    }

    private void drawActionButton(GameAssets assets, Rectangle r, String title, String sub,
                                  boolean hovered, Color hoverBg, Color baseBg, Color accent) {
        drawBox(assets, r.x, r.y, r.width, r.height, hovered ? hoverBg : baseBg, hovered ? Color.WHITE : accent);
        drawCentered(assets.getUiFont(), title, r.x + r.width * 0.5f, r.y + 36f, hovered ? Color.WHITE : accent);
        drawCentered(assets.getSmallFont(), sub, r.x + r.width * 0.5f, r.y + 16f, new Color(0.84f, 0.82f, 0.76f, 0.92f));
    }

    private void drawPanelFrame(GameAssets assets, float x, float y, float w, float h, String title) {
        drawBox(assets, x, y, w, h, new Color(0.045f, 0.042f, 0.046f, 0.91f), new Color(0.62f, 0.50f, 0.28f, 0.95f));
        batch.setColor(0.11f, 0.085f, 0.055f, 0.96f);
        batch.draw(assets.getWhitePixel(), x + 2f, y + h - 36f, w - 4f, 34f);
        batch.setColor(0.62f, 0.50f, 0.28f, 0.88f);
        batch.draw(assets.getWhitePixel(), x + 2f, y + h - 37f, w - 4f, 1.5f);
        batch.setColor(Color.WHITE);
        drawCentered(assets.getSmallFont(), title, x + w * 0.5f, y + h - 13f, new Color(0.96f, 0.84f, 0.52f, 1f));
    }

    private void drawCover(Texture tex, float sw, float sh) {
        float imgAspect = (float) tex.getWidth() / Math.max(1, tex.getHeight());
        float scrAspect = sw / Math.max(1f, sh);
        float drawW, drawH;
        if (scrAspect > imgAspect) {
            drawW = sw;
            drawH = sw / imgAspect;
        } else {
            drawH = sh;
            drawW = sh * imgAspect;
        }
        batch.draw(tex, (sw - drawW) * 0.5f, (sh - drawH) * 0.5f, drawW, drawH);
    }

    private float drawWrappedLine(BitmapFont font, String text, float x, float y, float maxWidth, Color color) {
        font.setColor(color);
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        float cy = y;
        for (String w : words) {
            String candidate = line.isEmpty() ? w : line + " " + w;
            layout.setText(font, candidate);
            if (layout.width > maxWidth && !line.isEmpty()) {
                font.draw(batch, line.toString(), x, cy);
                cy -= 17f;
                line = new StringBuilder(w);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) {
            font.draw(batch, line.toString(), x, cy);
            cy -= 17f;
        }
        font.setColor(Color.WHITE);
        return cy;
    }

    private void drawCentered(BitmapFont font, String text, float cx, float y, Color color) {
        font.setColor(color);
        layout.setText(font, text);
        font.draw(batch, text, cx - layout.width * 0.5f, y);
        font.setColor(Color.WHITE);
    }

    private void drawBox(GameAssets assets, float x, float y, float w, float h, Color bg, Color border) {
        batch.setColor(bg);
        batch.draw(assets.getWhitePixel(), x, y, w, h);
        batch.setColor(border);
        batch.draw(assets.getWhitePixel(), x, y, w, 2f);
        batch.draw(assets.getWhitePixel(), x, y + h - 2f, w, 2f);
        batch.draw(assets.getWhitePixel(), x, y, 2f, h);
        batch.draw(assets.getWhitePixel(), x + w - 2f, y, 2f, h);
        batch.setColor(Color.WHITE);
    }

    @Override
    public void dispose() {
        discoveryClient.close();
        batch.dispose();
    }
}
