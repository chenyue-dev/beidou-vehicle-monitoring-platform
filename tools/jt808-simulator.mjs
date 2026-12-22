import net from 'node:net'

const args = process.argv.slice(2)
function argument(name, fallback) {
  const index = args.indexOf(`--${name}`)
  return index >= 0 && args[index + 1] ? args[index + 1] : fallback
}

const host = argument('host', '127.0.0.1')
const port = Number(argument('port', '8686'))
const terminalId = argument('terminal', '013800000001')
const baseLatitude = Number(argument('lat', '30.9132'))
const baseLongitude = Number(argument('lng', '121.8865'))
const intervalMs = Number(argument('interval', '3000'))
const heartbeatIntervalMs = Number(argument('heartbeat-interval', '30000'))
const once = args.includes('--once')

let serial = 0
let tick = 0
let started = false
let incoming = Buffer.alloc(0)

function nextSerial() {
  const value = serial
  serial = (serial + 1) & 0xffff
  return value
}

function unsignedShort(value) {
  return [(value >> 8) & 0xff, value & 0xff]
}

function int32(value) {
  return [
    (value >> 24) & 0xff,
    (value >> 16) & 0xff,
    (value >> 8) & 0xff,
    value & 0xff,
  ]
}

function checksum(bytes) {
  return bytes.reduce((value, byte) => value ^ byte, 0)
}

function escape(bytes) {
  const result = []
  for (const byte of bytes) {
    if (byte === 0x7e) result.push(0x7d, 0x02)
    else if (byte === 0x7d) result.push(0x7d, 0x01)
    else result.push(byte)
  }
  return result
}

function unescapeBytes(bytes) {
  const result = []
  for (let index = 0; index < bytes.length; index += 1) {
    const value = bytes[index]
    if (value !== 0x7d) {
      result.push(value)
      continue
    }
    index += 1
    const next = bytes[index]
    if (next === 0x01) result.push(0x7d)
    else if (next === 0x02) result.push(0x7e)
    else throw new Error('invalid JT/T 808 escape sequence')
  }
  return Buffer.from(result)
}

function bcdTime(date = new Date(Date.now() + 8 * 60 * 60 * 1000)) {
  const value =
    String(date.getUTCFullYear()).slice(-2) +
    String(date.getUTCMonth() + 1).padStart(2, '0') +
    String(date.getUTCDate()).padStart(2, '0') +
    String(date.getUTCHours()).padStart(2, '0') +
    String(date.getUTCMinutes()).padStart(2, '0') +
    String(date.getUTCSeconds()).padStart(2, '0')
  return value.match(/.{2}/g).map((pair) => {
    const high = pair.charCodeAt(0) - 48
    const low = pair.charCodeAt(1) - 48
    return (high << 4) | low
  })
}

function locationBody() {
  const latitude = Math.round((baseLatitude + Math.sin(tick / 4) * 0.0007) * 1_000_000)
  const longitude = Math.round((baseLongitude + Math.cos(tick / 5) * 0.0009) * 1_000_000)
  const speed = Math.round(28 + Math.abs(Math.sin(tick / 3)) * 18) * 10
  return [
    ...int32(0x00000002),
    ...int32(0x00000003),
    ...int32(latitude),
    ...int32(longitude),
    0,
    12,
    ...unsignedShort(speed),
    0,
    90,
    ...bcdTime(),
  ]
}

function terminalBytes() {
  if (!/^[0-9A-Fa-f]{12}$/.test(terminalId)) {
    throw new Error('terminal must be 12 hexadecimal BCD characters')
  }
  return terminalId.match(/.{2}/g).map((pair) => Number.parseInt(pair, 16))
}

function registrationBody() {
  const body = Buffer.alloc(37)
  body.writeUInt16BE(0, 0)
  body.writeUInt16BE(0, 2)
  Buffer.from('BDFLT', 'ascii').copy(body, 4)
  Buffer.from('BD-808', 'ascii').copy(body, 9)
  body[29] = 0
  Buffer.from(terminalBytes()).copy(body, 30)
  body[36] = 1
  return body
}

function frame(messageId, body, messageSerial) {
  const headerAndBody = [
    ...unsignedShort(messageId),
    ...unsignedShort(body.length),
    ...terminalBytes(),
    ...unsignedShort(messageSerial),
    ...body,
  ]
  return Buffer.from([0x7e, ...escape([...headerAndBody, checksum(headerAndBody)]), 0x7e])
}

const socket = net.createConnection({ host, port }, () => {
  console.log(`connected to ${host}:${port}, terminal=${terminalId}`)
  const messageSerial = nextSerial()
  socket.write(frame(0x0100, registrationBody(), messageSerial))
  console.log(`sent 0x0100 registration serial=${messageSerial}`)
})

function startTraffic() {
  if (started) return
  started = true

  const sendLocation = () => {
    const messageSerial = nextSerial()
    const packet = frame(0x0200, locationBody(), messageSerial)
    socket.write(packet)
    console.log(`sent 0x0200 location serial=${messageSerial} bytes=${packet.length}`)
    tick += 1
    if (once) {
      setTimeout(() => socket.end(), 500)
    }
  }

  const sendHeartbeat = () => {
    const messageSerial = nextSerial()
    const packet = frame(0x0002, [], messageSerial)
    socket.write(packet)
    console.log(`sent 0x0002 heartbeat serial=${messageSerial} bytes=${packet.length}`)
  }

  if (once) {
    sendLocation()
    return
  }
  sendHeartbeat()
  setInterval(sendHeartbeat, heartbeatIntervalMs)
  setInterval(sendLocation, intervalMs)
}

function handleIncoming(messageId, body) {
  if (messageId === 0x8100) {
    const result = body[2]
    if (result !== 0) {
      console.error(`registration failed, result=${result}`)
      socket.end()
      return
    }
    const authCode = body.subarray(3).toString('ascii')
    console.log(`registered, auth code=${authCode}`)
    const messageSerial = nextSerial()
    socket.write(frame(0x0102, Buffer.from(authCode, 'ascii'), messageSerial))
    console.log(`sent 0x0102 authentication serial=${messageSerial}`)
    startTraffic()
  } else if (messageId === 0x8001) {
    console.log(`platform 0x8001 response result=${body[2]}`)
  }
}

function parseIncoming(chunk) {
  incoming = Buffer.concat([incoming, chunk])
  while (true) {
    const start = incoming.indexOf(0x7e)
    if (start < 0) {
      incoming = Buffer.alloc(0)
      return
    }
    if (start > 0) incoming = incoming.subarray(start)
    const end = incoming.indexOf(0x7e, 1)
    if (end < 0) return
    const raw = incoming.subarray(1, end)
    incoming = incoming.subarray(end + 1)
    if (raw.length < 13) continue
    let content
    try {
      content = unescapeBytes(raw)
    } catch {
      continue
    }
    if (content.length < 13) continue
    const messageId = content.readUInt16BE(0)
    const bodyLength = content.readUInt16BE(2) & 0x03ff
    if (content.length < 12 + bodyLength + 1) continue
    handleIncoming(messageId, content.subarray(12, 12 + bodyLength))
  }
}

socket.on('data', parseIncoming)

socket.on('error', (error) => {
  console.error(`socket error: ${error.message}`)
  process.exitCode = 1
})

socket.on('close', () => {
  console.log('connection closed')
})

process.on('SIGINT', () => {
  socket.end()
  process.exit(0)
})
