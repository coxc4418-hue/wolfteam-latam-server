# PORT_ANALYSIS — WolfTeam Server Network Architecture

| Servicio | Protocolo | Puerto Servidor | Descripción / Función |
| :--- | :--- | :--- | :--- |
| **Login Server (CCommEngine)** | TCP | **8444** | Autenticación del launcher / cliente inicial. Intercambio de credenciales y handshake de login. |
| **Broker Server** | TCP | **40706** | Lista de mundos / servidores, canales y reenvío al Game Server. |
| **Game Server (Principal)** | TCP | **40707** | Conexión principal de canal, inventario, tienda, creación y gestión de salas (Rooms). |
| **Game Server Match UDP** | UDP | **40707** | Recepción de registro UDP inicial (Type-2 / LithTech unconnected TOKEN 0x0000FFCC). |
| **Match Listener / Crypto** | UDP | **40708** | Listener LithTech match conectado con cifrado Blowfish (bf_schedule.bin). |
| **Bot-Peer Listener** | UDP | **40709** | Endpoint sintético para tráfico P2P con bots de IA. |
| **P2P Relay (Atlas)** | UDP | **40710** | Puerto de retransmisión P2P para tráfico UDP entre jugadores humanos. |
| **Web API / PHP** | TCP | **80** | API HTTP de base de datos e inventario (/wolfteam/). |
| **Admin Panel Web** | TCP | **8080** | Panel administrativo web. |
| **Client Local Endpoints** | UDP | **Efímeros (ej. 34910, 53028)** | Puertos dinámicos asignados por el SO del cliente para sockets UDP del juego. |
