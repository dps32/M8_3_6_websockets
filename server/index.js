const express = require('express');
const http = require('http');
const { WebSocketServer } = require('ws');
const { v4: uuidv4 } = require('uuid');

const app = express();
const httpServer = http.createServer(app);
const wss = new WebSocketServer({ server: httpServer });

const port = 8888;
const clients = {};

app.use(express.static('public'));
app.get('/', root);

wss.on('connection', function connection(ws) {
    const userId = uuidv4();
    console.log('Nueva conexión: ' + userId);

    clients[userId] = {
        id: userId,
        ws: ws,
        pos: null
    };

    ws.send(JSON.stringify({
        type: 'welcome',
        id: userId
    }));

    ws.on('message', function message(data) {
        handleClientMessage(userId, data);
    });

    ws.on('close', function close() {
        console.log('Cerrando conexión: ' + userId);
        delete clients[userId];
    });

    ws.on('error', function error(err) {
        console.error('Error en WS ' + userId + ':', err.message);
    });
});

httpServer.listen(port, appListen);

function appListen() {
    console.log('WebSocket server listening on http://localhost:' + port);
}

function root(req, res) {
    res.send('IETI Game WebSocket Server');
}

function handleClientMessage(userId, data) {
    let text;

    try {
        text = data.toString();
        const posData = JSON.parse(text);

        if (typeof posData.x !== 'number' || typeof posData.y !== 'number') {
            return;
        }

        clients[userId].pos = {
            x: posData.x,
            y: posData.y
        };

        const packet = {
            type: 'position',
            id: userId,
            x: posData.x,
            y: posData.y
        };

        console.log('Pos data:', JSON.stringify(packet));
        broadcast(JSON.stringify(packet));
    } catch (e) {
        console.log('ERROR descodificant pos: ' + e);
    }
}

function broadcast(messageAsString) {
    for (const id in clients) {
        const client = clients[id];

        if (!client || !client.ws || client.ws.readyState !== 1) {
            continue;
        }

        client.ws.send(messageAsString);
    }
}
