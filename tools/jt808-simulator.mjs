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

let serial = 1
let tick = 0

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

  const sendLocation = () => {
    const messageSerial = serial++ & 0xffff
    const packet = frame(0x0200, locationBody(), messageSerial)
    socket.write(packet)
    console.log(`sent 0x0200 serial=${messageSerial} bytes=${packet.length}`)
    tick++
    if (once) {
      setTimeout(() => socket.end(), 500)
    }
  }

  const sendHeartbeat = () => {
    const messageSerial = serial++ & 0xffff
    const packet = frame(0x0001, [], messageSerial)
    socket.write(packet)
    console.log(`sent 0x0001 heartbeat serial=${messageSerial} bytes=${packet.length}`)
  }

  sendLocation()
  if (!once) {
    sendHeartbeat()
    setInterval(sendHeartbeat, heartbeatIntervalMs)
    setInterval(sendLocation, intervalMs)
  }
})

socket.on('data', (data) => {
  console.log(`received ${data.toString('hex').toUpperCase()}`)
})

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
