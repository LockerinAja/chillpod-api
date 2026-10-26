# MQTT Contract

Version 1.0.0. Applies to the ESP32 firmware and the Spring Boot backend.

## 1. General rules

- Broker is EMQX over TLS on port 8883.
- Payloads are UTF-8 JSON objects.
- Every payload has `"v": 1`. Receivers drop messages with an unknown `v`.
- All timestamps are UTC ISO 8601 with a trailing `Z`, for example `2026-10-24T09:15:30Z`.
- The device publishes nothing until NTP sync succeeds, except the LWT registered at connect.
- `locId` and `boxId` are UUID strings. Topics are lowercase.
- Unknown fields are ignored by receivers.
- Malformed JSON or unknown ids are dropped without a reply.

## 2. Credentials and ACLs

| Client  | Username      | Client ID     | Publish                                                                                                                                                               | Subscribe                                                                |
|---------|---------------|---------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------|
| Device  | `dev-{locId}` | `dev-{locId}` | `locker/{locId}/status`, `locker/{locId}/event`, `locker/{locId}/box/+/reading`, `locker/{locId}/box/+/event`, `locker/{locId}/command-result`, `locker/{locId}/pong` | `locker/{locId}/command`, `locker/{locId}/config`, `locker/{locId}/ping` |
| Backend | `backend`     | `backend-1`   | `locker/#`                                                                                                                                                            | `locker/#`                                                               |

- The backend uses a persistent session (clean start false) with a fixed client ID. Only one backend instance may run.
- The device uses a persistent session so QoS 1 messages are held while it is briefly offline.

## 3. Topics

All topics start with `locker/{locId}/`.

| Topic suffix          | Direction         | QoS | Retained | Purpose                            |
|-----------------------|-------------------|-----|----------|------------------------------------|
| `status`              | device to backend | 1   | yes      | Online announcement and LWT        |
| `box/{boxId}/reading` | device to backend | 0   | no       | Periodic box reading               |
| `box/{boxId}/event`   | device to backend | 1   | no       | Box event                          |
| `event`               | device to backend | 1   | no       | Location event not tied to one box |
| `command-result`      | device to backend | 1   | no       | Command results                    |
| `pong`                | device to backend | 1   | no       | Ping replies                       |
| `command`             | backend to device | 1   | no       | Commands                           |
| `config`              | backend to device | 1   | yes      | Full valid PIN list and box flags  |
| `ping`                | backend to device | 1   | no       | Latency probe                      |

Backend subscriptions: `locker/+/status`, `locker/+/event`, `locker/+/box/+/reading`, `locker/+/box/+/event`,
`locker/+/command-result`, `locker/+/pong`.

## 4. Device to backend

### 4.1 status

Published retained at QoS 1 right after connect, then every 60 seconds as a keepalive signal.

```json
{
  "v": 1,
  "state": "online",
  "ts": "2026-10-24T09:15:30Z",
  "fw": "1.0.0",
  "boxCount": 1
}
```

The LWT is registered at connect on the same topic, retained, QoS 1.

```json
{
  "v": 1,
  "state": "offline"
}
```

The LWT has no reliable timestamp. The backend uses its receive time.

### 4.2 reading

Published per box every 5 seconds at QoS 0. Readings are not queued while offline.

```json
{
  "v": 1,
  "ts": "2026-10-24T09:15:35Z",
  "temperatureC": 4.8,
  "humidityPct": 61.2,
  "objectPresent": true,
  "doorOpen": false,
  "locked": true,
  "coolerOn": true
}
```

| Field           | Type           | Notes                           |
|-----------------|----------------|---------------------------------|
| `temperatureC`  | number or null | Null when the sensor read fails |
| `humidityPct`   | number or null | Null when the sensor read fails |
| `objectPresent` | boolean        | After debounce                  |
| `doorOpen`      | boolean        | From the door sensor            |
| `locked`        | boolean        | Lock state                      |
| `coolerOn`      | boolean        | Peltier state                   |

Offline rule. The backend marks a location Offline when no reading or status arrives for 15 seconds.

### 4.3 box event

Published on `box/{boxId}/event` at QoS 1 when they happen.

```json
{
  "v": 1,
  "eventId": "b7d0a1c2-3e4f-4a5b-8c6d-7e8f9a0b1c2d",
  "ts": "2026-10-24T09:16:02Z",
  "type": "pin_used",
  "queued": false,
  "data": {
    "pinId": "0f1e2d3c-4b5a-4968-8776-655443322110",
    "pinType": "customer"
  }
}
```

| Field     | Type        | Notes                                                   |
|-----------|-------------|---------------------------------------------------------|
| `eventId` | UUID string | Generated by the device. The backend deduplicates on it |
| `ts`      | timestamp   | When the event occurred, not when it was sent           |
| `type`    | string      | See the table below                                     |
| `queued`  | boolean     | True when the event was held during an offline period   |
| `data`    | object      | Only for types that need it                             |

| Type              | `data`                                               |
|-------------------|------------------------------------------------------|
| `pin_used`        | `pinId` (UUID), `pinType` (`customer` or `delivery`) |
| `door_opened`     | none                                                 |
| `door_closed`     | none                                                 |
| `object_appeared` | none                                                 |
| `object_removed`  | none                                                 |
| `thermal_cutoff`  | `reason` (`too_cold` or `run_too_long`)              |

Rules.

- `pin_used` is sent only for a PIN accepted from the saved list. The device marks a single use PIN as consumed locally
  at the same moment.
- The device keeps up to 100 queued event. When full, it drops the oldest.
- Queued event are sent in order after reconnect.

### 4.4 location event

Published on `event` at QoS 1. Same envelope as box event, without a box.

| Type             | `data`                                                                |
|------------------|-----------------------------------------------------------------------|
| `keypad_lockout` | `until` (timestamp when the lockout ends), `failedAttempts` (integer) |

### 4.5 command-result

```json
{
  "v": 1,
  "commandId": "6c1d2e3f-4a5b-4c6d-8e7f-90a1b2c3d4e5",
  "boxId": "2b3c4d5e-6f70-4812-93a4-b5c6d7e8f901",
  "ok": true,
  "error": null,
  "ts": "2026-10-24T09:17:00Z"
}
```

| Field   | Type           | Notes                                                                               |
|---------|----------------|-------------------------------------------------------------------------------------|
| `ok`    | boolean        | Result of the command                                                               |
| `error` | string or null | One of `expired`, `unknown_box`, `unsupported`, `hardware_fault` when `ok` is false |

### 4.6 pong

```json
{
  "v": 1,
  "pingId": "9a8b7c6d-5e4f-4321-a0b9-c8d7e6f5a4b3",
  "ts": "2026-10-24T09:17:30Z"
}
```

The device replies immediately and echoes `pingId` unchanged. The backend measures the round trip with its own clock and
ignores `ts`.

## 5. Backend to device

### 5.1 command

```json
{
  "v": 1,
  "commandId": "6c1d2e3f-4a5b-4c6d-8e7f-90a1b2c3d4e5",
  "boxId": "2b3c4d5e-6f70-4812-93a4-b5c6d7e8f901",
  "type": "unlock",
  "issuedAt": "2026-10-24T09:16:59Z",
  "expiresAt": "2026-10-24T09:17:09Z"
}
```

| Type              | Device behavior                                                                                                           |
|-------------------|---------------------------------------------------------------------------------------------------------------------------|
| `unlock`          | Release the lock for about 5 seconds, then relock                                                                         |
| `deactivate`      | Disable the keypad for the box. Remote `unlock` commands still work                                                       |
| `activate`        | Enable the keypad for the box                                                                                             |
| `maintenance_on`  | Acknowledge only. May show a marker on the LCD                                                                            |
| `maintenance_off` | Acknowledge only                                                                                                          |
| `cooler_off`      | Stop the cooler now and keep it off until the object is removed or the `cooling` flag changes in a later `config` message |
| `reset`           | Relock, clear local door and object state, and resume normal control                                                      |

Rules.

- The device ignores a command whose `expiresAt` has passed and replies with `ok: false` and `error: expired`.
- The device remembers the last 32 command ids. For a repeated id it replies with the stored result and does not act
  again.
- The backend marks a command failed when no result arrives within 10 seconds.
- `deactivate` and `activate` also arrive through the `config` flags. The device applies whichever is newer.

### 5.2 config

Published retained at QoS 1. The payload is the full current state for the location. Each new message replaces the
previous one.

```json
{
  "v": 1,
  "generatedAt": "2026-10-24T09:00:00Z",
  "revision": 1792832400000,
  "box": [
    {
      "boxId": "2b3c4d5e-6f70-4812-93a4-b5c6d7e8f901",
      "enabled": true,
      "cooling": false
    }
  ],
  "pin": [
    {
      "pinId": "0f1e2d3c-4b5a-4968-8776-655443322110",
      "boxId": "2b3c4d5e-6f70-4812-93a4-b5c6d7e8f901",
      "type": "customer",
      "salt": "a1b2c3d4e5f60718293a4b5c6d7e8f90",
      "hash": "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
      "validFrom": "2026-10-24T10:00:00Z",
      "validTo": "2026-10-24T12:00:00Z",
      "singleUse": false
    }
  ]
}
```

Box flags.

| Field     | Meaning                                                                                                                                                        |
|-----------|----------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `enabled` | False only while the box is Deactivated. The keypad is disabled for a disabled box                                                                             |
| `cooling` | True while a Cooling booking is running on the box and its cooler has not been turned off. The cooler may run only while this is true and an object is present |

PIN fields.

| Field                  | Type        | Notes                                        |
|------------------------|-------------|----------------------------------------------|
| `pinId`                | UUID string | Reported back in `pin_used`                  |
| `type`                 | string      | `customer` or `delivery`                     |
| `salt`                 | hex string  | 16 random bytes, 32 lowercase hex characters |
| `hash`                 | hex string  | 64 lowercase hex characters                  |
| `validFrom`, `validTo` | timestamps  | The PIN is accepted only inside this range   |
| `singleUse`            | boolean     | True for Delivery PINs                       |

Rules.

- The list contains only non cancelled, unused, unexpired PINs.
- `revision` is the generation time in epoch milliseconds. The device ignores a message with a revision lower than the
  one it stored.
- The device saves the full payload to flash on receipt and loads it at boot before the network is up.
- The backend republishes on every booking, cancellation, Delivery PIN, admin state, booking start, and booking end
  change.
- A PIN valid on one box is never accepted for another box.

### 5.3 ping

```json
{
  "v": 1,
  "pingId": "9a8b7c6d-5e4f-4321-a0b9-c8d7e6f5a4b3",
  "ts": "2026-10-24T09:17:30Z"
}
```

Sent every 30 seconds to each device that is online.

## 6. PIN hashing

- PINs are 10 characters long, 0-9A-D, uppercase.
- Hash function is SHA-256.
- Input is the raw salt bytes followed by the PIN as ASCII digit characters.
- `hash = lowercase_hex(SHA256(salt_bytes || pin_ascii))`
- The salt is decoded from its 32 character hex form to 16 bytes before hashing.
- Every PIN has its own salt.
- The keypad entry is checked by hashing it with the salt of each PIN in the list and comparing to the stored hash.
  Candidates are limited to PINs valid at the current time.

Test vector.

| Item       | Value                                                              |
|------------|--------------------------------------------------------------------|
| Salt (hex) | `00112233445566778899aabbccddeeff`                                 |
| PIN        | `01234567AB`                                                       |
| Hash       | `2b3543da626c52601983489d382c0d4c2490312802a20101a2b01459d663732b` |

## 7. Connection behavior

- Device connect sequence is connect with LWT, publish `status` online, subscribe to `command`, `config`, `ping`, then
  flush queued event.
- Keepalive is 30 seconds for both clients.
- Both clients reconnect automatically with exponential backoff capped at 30 seconds.
- While offline the device keeps the keypad and cooling control running from the saved PIN list and local state.

## 8. Changes

- Any change to a topic, field, or enum bumps the contract version in this file and in `openapi.yaml` when both are
  affected.
- Breaking changes increment `v` in the payloads and require firmware and backend to support both values during rollout.
- Additions of optional fields do not require a bump of `v`.
