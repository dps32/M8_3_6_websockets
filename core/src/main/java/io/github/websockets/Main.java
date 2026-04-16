package io.github.websockets;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.github.czyzby.websocket.WebSocket;
import com.github.czyzby.websocket.WebSocketListener;
import com.github.czyzby.websocket.WebSockets;

import java.util.Locale;


public class Main extends ApplicationAdapter {
    private static final float WORLD_WIDTH = 8f;
    private static final float WORLD_HEIGHT = 5f;

    private static final int IDLE = 0;
    private static final int UP = 1;
    private static final int DOWN = 2;
    private static final int LEFT = 3;
    private static final int RIGHT = 4;

    private SpriteBatch batch;
    private ShapeRenderer shapeRenderer;
    private Texture image;
    private OrthographicCamera camera;
    private Viewport viewport;

    private Rectangle up;
    private Rectangle down;
    private Rectangle left;
    private Rectangle right;

    private final Vector2 playerPosition = new Vector2();

    private final float playerSpeed = 2.2f;
    private final float playerSize = 0.75f;

    private WebSocket socket;
    private String address = "localhost";
    private final int port = 8888;
    private float lastSentX = 0f;
    private float lastSentY = 0f;

    @Override
    public void create() {
        batch = new SpriteBatch();
        shapeRenderer = new ShapeRenderer();
        image = new Texture("libgdx.png");

        camera = new OrthographicCamera();
        viewport = new FitViewport(WORLD_WIDTH, WORLD_HEIGHT, camera);
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());

        // jugador en el centro al iniciar
        playerPosition.set(WORLD_WIDTH * 0.5f, WORLD_HEIGHT * 0.5f);
        connectToServer();
    }



    @Override
    public void render() {
        float delta = Gdx.graphics.getDeltaTime();

        // leer la dirección desde las zonas táctiles y mover al jugador
        int direction = virtualJoystickControl();
        updatePlayerPosition(direction, delta);
        sendPositionIfChanged();

        ScreenUtils.clear(0.15f, 0.15f, 0.2f, 1f);
        camera.update();
        shapeRenderer.setProjectionMatrix(camera.combined);
        batch.setProjectionMatrix(camera.combined);

        // Dibujamos las zonas del joystick con transparencia
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(1f, 1f, 1f, 0.12f);
        shapeRenderer.rect(up.x, up.y, up.width, up.height);
        shapeRenderer.rect(down.x, down.y, down.width, down.height);
        shapeRenderer.rect(left.x, left.y, left.width, left.height);
        shapeRenderer.rect(right.x, right.y, right.width, right.height);
        shapeRenderer.end();

        Gdx.gl.glDisable(GL20.GL_BLEND);

        // calcular el centro del jugador
        float drawWidth = playerSize;
        float drawHeight = playerSize;
        float drawX = playerPosition.x - drawWidth * 0.5f;
        float drawY = playerPosition.y - drawHeight * 0.5f;

        batch.begin();
        batch.draw(image, drawX, drawY, drawWidth, drawHeight);
        batch.end();
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
        rebuildTouchRegions();
    }

    @Override
    public void dispose() {
        if (socket != null) {
            socket.close();
        }
        shapeRenderer.dispose();
        batch.dispose();
        image.dispose();
    }

    private void rebuildTouchRegions() {
        // las areas del joyskci
        up = new Rectangle(0, WORLD_HEIGHT * 2f / 3f, WORLD_WIDTH, WORLD_HEIGHT / 3f);
        down = new Rectangle(0, 0, WORLD_WIDTH, WORLD_HEIGHT / 3f);
        left = new Rectangle(0, 0, WORLD_WIDTH / 3f, WORLD_HEIGHT);
        right = new Rectangle(WORLD_WIDTH * 2f / 3f, 0, WORLD_WIDTH / 3f, WORLD_HEIGHT);
    }

    private int virtualJoystickControl() {
        // Revisamos varios punteros para soportar multitáctil
        for (int i = 0; i < 10; i++) {
            if (Gdx.input.isTouched(i)) {
                Vector3 touchPosition = new Vector3();
                touchPosition.set(Gdx.input.getX(i), Gdx.input.getY(i), 0);
                viewport.unproject(touchPosition);

                if (up.contains(touchPosition.x, touchPosition.y)) {
                    return UP;
                } else if (down.contains(touchPosition.x, touchPosition.y)) {
                    return DOWN;
                } else if (left.contains(touchPosition.x, touchPosition.y)) {
                    return LEFT;
                } else if (right.contains(touchPosition.x, touchPosition.y)) {
                    return RIGHT;
                }
            }
        }
        return IDLE;
    }

    private void updatePlayerPosition(int direction, float delta) {
        // Movimiento por ejes según la dirección activa
        if (direction == UP) {
            playerPosition.y += playerSpeed * delta;
        } else if (direction == DOWN) {
            playerPosition.y -= playerSpeed * delta;
        } else if (direction == LEFT) {
            playerPosition.x -= playerSpeed * delta;
        } else if (direction == RIGHT) {
            playerPosition.x += playerSpeed * delta;
        }

        // Limitamos la posición para que el jugador no salga de pantalla
        float halfSize = playerSize * 0.5f;
        playerPosition.x = MathUtils.clamp(playerPosition.x, halfSize, WORLD_WIDTH - halfSize);
        playerPosition.y = MathUtils.clamp(playerPosition.y, halfSize, WORLD_HEIGHT - halfSize);
    }

    private void connectToServer() {
        // para el emulador de android localhost
        if (Gdx.app.getType() == Application.ApplicationType.Android) {
            address = "10.0.2.2";
        }

        socket = WebSockets.newSocket(WebSockets.toWebSocketUrl(address, port));
        socket.setSendGracefully(false);
        socket.addListener(new GameSocketListener());
        socket.connect();
    }

    private void sendPositionIfChanged() {
        // Solo enviamos cuando la posición cambia para reducir tráfico.
        if (socket == null || !socket.isOpen()) {
            return;
        }

        if (playerPosition.x != lastSentX || playerPosition.y != lastSentY) {
            String x = String.valueOf(playerPosition.x);
            String y = String.valueOf(playerPosition.y);
            String message = "{\"x\":" + x + ",\"y\":" + y + "}";

            socket.send(message);
            lastSentX = playerPosition.x;
            lastSentY = playerPosition.y;
        }
    }

        // Listener del websocket
    private static class GameSocketListener implements WebSocketListener {
        @Override
        public boolean onOpen(WebSocket webSocket) {
            Gdx.app.log("WS", "Conexión abierta");
            return false;
        }

        @Override
        public boolean onClose(WebSocket webSocket, int closeCode, String reason) {
            Gdx.app.log("WS", "Conexión cerrada: " + reason);
            return false;
        }

        @Override
        public boolean onMessage(WebSocket webSocket, String packet) {
            Gdx.app.log("WS", "Mensaje: " + packet);
            return false;
        }

        @Override
        public boolean onMessage(WebSocket webSocket, byte[] packet) {
            Gdx.app.log("WS", "Tamaño del mensaje binario: " + packet.length);
            return false;
        }

        @Override
        public boolean onError(WebSocket webSocket, Throwable error) {
            Gdx.app.error("WS", "Error de socket", error);
            return false;
        }
    }
}
