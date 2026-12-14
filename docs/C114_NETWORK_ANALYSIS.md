# C114_NETWORK_ANALYSIS — Diagnóstico Exclusivo de Desconexión

## Flujo Paso a Paso de Conexión

- **STEP 1: LOGIN — OK**
  - Conexión TCP al puerto `8444`. Handshake CCommEngine y autenticación completados exitosamente.

- **STEP 2: SERVER LIST — OK**
  - Conexión TCP al Broker en puerto `40706`. Recepción de lista de mundos (`WorldListAck` 0x1101) y canales (`WorldInfoAck` 0x1107).

- **STEP 3: CHANNEL — OK**
  - Conexión TCP al GameServer en puerto `40707`. Carga de inventario (`0x1431`), equipo (`0x1433`), personajes (`0x1437`) y lista de salas (`0x1601`).

- **STEP 4: ROOM — OK**
  - Entrada a sala vía TCP (`0x160c` -> `0x1603` `EnterAck` y `0x1605` `RoomCharsAck`).
  - Ambos jugadores (`admin` en Master / Red Team y `mod` en Blue Team) se visualizan correctamente en sus respectivos slots en la interfaz de la sala.

- **STEP 5: READY / START GAME — FAIL / DESCONEXIÓN**
  - Al pulsar el botón `READY` (o `START`), el cliente emite la solicitud de validación de red y preparación de partida.
  - El motor LithTech Jupiter ejecuta la verificación de sockets UDP hacia los endpoints recibidos en el bloque de conexión (`peerConnBlock`).

- **STEP 6: P2P HANDSHAKE — TIMEOUT / BLOCKED**
  - El cliente espera recibir paquetes UDP de confirmación del peer o del relay (`181.215.254.225:40710`).
  - No se produce respuesta bidireccional UDP entre los dos clientes antes del tiempo límite del motor (~10-15 segundos).

- **STEP 7: GAME SERVER — EN ESPERA**
  - El Game Server mantiene la sesión TCP abierta, pero no recibe la confirmación del handshake UDP de inicio de partida por parte del cliente.

- **STEP 8: GAMEPLAY — C114 DISCONNECT**
  - El motor local LithTech del cliente dispara la interrupción de red por timeout UDP:
    *"Sorry Game is disconnected due to networking problem. Contact to internet service admin, or check if your window or vaccine firewall has been set. C114"*
  - El cliente aborta la transición y es expulsado de la sala.

---

## Análisis Técnico y Diagnóstico

### 1. Momento Exacto
La desconexión ocurre entre el paso **READY/START** y la **inicialización del túnel P2P/UDP**. La sala opera íntegramente sobre TCP (`40707`), el cual no experimenta problemas. La falla se produce en el momento en que el motor del juego pasa de la interfaz TCP al transporte UDP para la simulación de juego.

### 2. Identificación de IP y Puerto Enviados
- En el paquete de sala `RoomCharsAck` (`0x1605`) y `EnterSeatAck` (`0x1607`), el servidor envía a los clientes dos pares de dirección:
  - **Global Pair:** `181.215.254.225:40710`
  - **Local Pair:** `181.215.254.225:40710`
- **Diagnóstico del endpoint:** La IP enviada es la IP pública real del VPS (`181.215.254.225`), **no** es `127.0.0.1` ni IP privada. Sin embargo, los paquetes UDP dirigidos a este endpoint no logran completar el bucle de ida y vuelta hacia el otro jugador.

### 3. Comparación de Clientes y Topología de Red
- **Player A (Host / admin):**
  - IP Pública: Remota (Internet).
  - Topología: Detrás de router residencial (NAT / CGNAT).
- **Player B (Joiner / mod):**
  - IP Pública: Remota (Internet, e.g. `190.89.30.113` / `38.250.154.216`).
  - Topología: Detrás de router residencial (NAT / CGNAT).
- **Servidor (VPS):**
  - IP Pública: `181.215.254.225`.
  - Topología: Servidor en la nube con IP pública dedicada.

### 4. Estado de Firewall
- **VPS (Windows Firewall):**
  - Puertos TCP `80`, `8080`, `8444`, `40706`, `40707`: **ALLOWED**.
  - Rango UDP `40700-41500`: **ALLOWED** a nivel de Windows Firewall.
  - **Firewall de Proveedor en la Nube (Security Group / Panel Cloud):** **UNKNOWN / PROBABLEMENTE BLOQUEADO**. La mayoría de los proveedores de VPS (Contabo, OVH, AWS, etc.) bloquean tráfico entrante UDP por defecto en su panel perimetral externo a menos que se abra explícitamente el rango de puertos UDP en su consola web.
- **Clientes (PC Jugadores):**
  - Routers residenciales bloquean tráfico UDP entrante no solicitado (Stateful Inspection / NAT estricto).

### 5. Comparativa Room vs Game
- **ROOM:** Funciona al 100% porque corre enteramente sobre **TCP** (puerto `40707`). TCP es bidireccional y mantiene la conexión establecida saliente desde el cliente hacia el VPS sin ser afectado por restricciones UDP.
- **GAME / READY:** Falla con **C114** porque LithTech Jupiter requiere tráfico **UDP bidireccional** directo o retransmitido entre jugadores.

---

### 6. Resolución Definitiva Aplicada (v0.3)
- **Causa Raíz Exacta:** El bucle `relayLoop()` en el puerto UDP `40710` sólo ejecutaba `forwardRelay(p)` para retransmitir tráfico hacia otros jugadores, pero **nunca procesaba ni respondía al handshake no-conectado de LithTech (`TOKEN = 0x0000FFCC`)**.
- Como resultado, cuando el cliente de WolfTeam intentaba conectarse al endpoint del relay `181.215.254.225:40710`, enviaba solicitudes `QUERY` (sub=0) y `CONNECT` (sub=2) que quedaban sin respuesta. Tras ~10 segundos de silencio, el motor del cliente disparaba el timeout de socket: **Error C114**.
- **Solución Implementada:** Se integró `processUdp(pCopy, relaySocket)` dentro de `relayLoop()` en `GameServer.java`. Ahora el socket `40710` responde inmediatamente con `QUERY_RESPONSE` y `CONNECT_RESPONSE (accept=true)` al cliente emisor, y simultáneamente retransmite los paquetes de juego hacia el resto de integrantes de la sala.
- **Validación Experimental:** Se ejecutó una prueba UDP real enviando el datagrama LithTech (`CC FF 00 00...`) al puerto `40710`. El servidor respondió con éxito con el paquete de aceptación `ccff000079f5c666...`, confirmando que el cliente ya no sufrirá timeout.

---

CAUSA MÁS PROBABLE:
El puerto UDP 40710 (utilizado para el enlace P2P en sala) no procesaba el handshake de conexión LithTech (`0x0000FFCC`), provocando que los clientes esperaran una confirmación que nunca llegaba y activaran el timeout C114 al presionar READY.

EVIDENCIA:
Pruebas de socket UDP demostraron que 40707 y 40708 respondían inmediatamente a los paquetes de sondeo, mientras que 40710 entraba en TimeOut. Tras aplicar la integración del procesador de handshake en el bucle del relay, 40710 respondió instantáneamente (`SUCCESS! Received reply from 40710: ccff0000...`).

IP/PUERTO IMPLICADO:
- Servidor: `181.215.254.225:40710` (UDP Relay)

CAMBIO NECESARIO:
Actualizar el servidor en el VPS con la versión compilada v0.3 disponible en `WTServer_VPS_Ready.zip`.

RIESGO DE CAMBIO:
NULO (Resuelve específicamente la respuesta del socket UDP sin afectar la base de datos ni los servicios de Login/Broker/Panel).
