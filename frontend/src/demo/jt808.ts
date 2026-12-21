import type { DecodeResult } from '../types'

const FLAG = 0x7e
const MAX_BODY_LENGTH = 1023
const SHANGHAI_OFFSET_MS = 8 * 60 * 60 * 1000

const ALARM_BITS = [
  '紧急报警',
  '超速报警',
  '疲劳驾驶',
  '危险预警',
  'GNSS 模块故障',
  'GNSS 天线未接或被剪断',
  '主电源欠压',
  '终端断电',
  'LCD 或显示器故障',
  'TTS 模块故障',
  '摄像头故障',
  '运输行业规定报警',
  '无卡',
  '超时停车',
  '区域越界',
  '路段偏离',
  '路线偏离',
  '车辆 VSS 故障',
  '车辆油量异常',
  '车辆被盗',
  '非法点火',
  '非法位移',
]

interface Jt808Frame {
  messageId: number
  terminalId: string
  serialNumber: number
  body: Uint8Array
}

function hexToBytes(hex: string): Uint8Array {
  const normalized = hex.replace(/\s+/g, '').replace(/0x/gi, '')
  if (normalized.length % 2 !== 0) {
    throw new Error('十六进制字符数量必须为偶数')
  }
  const result = new Uint8Array(normalized.length / 2)
  for (let index = 0; index < result.length; index += 1) {
    const high = Number.parseInt(normalized[index * 2], 16)
    const low = Number.parseInt(normalized[index * 2 + 1], 16)
    if (Number.isNaN(high) || Number.isNaN(low)) {
      throw new Error('包含非法十六进制字符')
    }
    result[index] = (high << 4) | low
  }
  return result
}

function bytesToHex(bytes: Uint8Array): string {
  return Array.from(bytes, (value) => value.toString(16).padStart(2, '0'))
    .join('')
    .toUpperCase()
}

function unescapeBytes(input: Uint8Array): Uint8Array {
  const output: number[] = []
  for (let index = 0; index < input.length; index += 1) {
    const value = input[index]
    if (value !== 0x7d) {
      output.push(value)
      continue
    }
    if (index + 1 >= input.length) {
      throw new Error('转义字符不完整')
    }
    index += 1
    const next = input[index]
    if (next === 0x01) {
      output.push(0x7d)
    } else if (next === 0x02) {
      output.push(0x7e)
    } else {
      throw new Error(`非法转义序列 7D${next.toString(16).padStart(2, '0').toUpperCase()}`)
    }
  }
  return Uint8Array.from(output)
}

function escapeBytes(input: Uint8Array): Uint8Array {
  const output: number[] = []
  for (const value of input) {
    if (value === FLAG) {
      output.push(0x7d, 0x02)
    } else if (value === 0x7d) {
      output.push(0x7d, 0x01)
    } else {
      output.push(value)
    }
  }
  return Uint8Array.from(output)
}

function checksum(input: Uint8Array, from: number, to: number): number {
  let value = 0
  for (let index = from; index < to; index += 1) {
    value ^= input[index]
  }
  return value
}

function decodeFrame(frame: Uint8Array): Jt808Frame {
  if (frame.length < 13) {
    throw new Error('报文长度不足')
  }
  let content: Uint8Array
  if (frame[0] === FLAG) {
    if (frame[frame.length - 1] !== FLAG) {
      throw new Error('报文缺少结束标识 0x7E')
    }
    content = unescapeBytes(frame.slice(1, frame.length - 1))
  } else {
    content = frame
  }
  if (content.length < 13) {
    throw new Error('消息头不完整')
  }
  const view = new DataView(content.buffer, content.byteOffset, content.byteLength)
  const messageId = view.getUint16(0)
  const attributes = view.getUint16(2)
  const bodyLength = attributes & 0x03ff
  if (bodyLength > MAX_BODY_LENGTH) {
    throw new Error('消息体长度超过协议上限')
  }
  const expectedLength = 12 + bodyLength + 1
  if (content.length !== expectedLength) {
    throw new Error(`消息长度不一致，期望 ${expectedLength}，实际 ${content.length}`)
  }
  const checksumIndex = expectedLength - 1
  const actualChecksum = checksum(content, 0, checksumIndex)
  const expectedChecksum = content[checksumIndex]
  if (actualChecksum !== expectedChecksum) {
    throw new Error(
      `校验码错误，期望 ${expectedChecksum.toString(16).padStart(2, '0').toUpperCase()}，计算得到 ${actualChecksum.toString(16).padStart(2, '0').toUpperCase()}`,
    )
  }
  return {
    messageId,
    terminalId: bytesToHex(content.slice(4, 10)),
    serialNumber: view.getUint16(10),
    body: content.slice(12, checksumIndex),
  }
}

function encodeFrame(frame: Jt808Frame): Uint8Array {
  if (frame.body.length > MAX_BODY_LENGTH) {
    throw new Error('消息体超过 1023 字节')
  }
  if (frame.terminalId.length !== 12) {
    throw new Error('终端 ID 必须为 12 位十六进制 BCD')
  }
  const content = new Uint8Array(12 + frame.body.length + 1)
  const view = new DataView(content.buffer)
  view.setUint16(0, frame.messageId)
  view.setUint16(2, frame.body.length)
  content.set(hexToBytes(frame.terminalId), 4)
  view.setUint16(10, frame.serialNumber)
  content.set(frame.body, 12)
  content[content.length - 1] = checksum(content, 0, content.length - 1)
  const escaped = escapeBytes(content)
  const result = new Uint8Array(escaped.length + 2)
  result[0] = FLAG
  result.set(escaped, 1)
  result[result.length - 1] = FLAG
  return result
}

function bcdByte(value: number): number {
  const high = (value & 0xf0) >> 4
  const low = value & 0x0f
  if (high > 9 || low > 9) {
    throw new Error('非法 BCD 数字')
  }
  return high * 10 + low
}

function decodeBcdTime(body: Uint8Array, offset: number): string {
  const year = 2000 + bcdByte(body[offset])
  const month = bcdByte(body[offset + 1])
  const day = bcdByte(body[offset + 2])
  const hour = bcdByte(body[offset + 3])
  const minute = bcdByte(body[offset + 4])
  const second = bcdByte(body[offset + 5])
  const utc = Date.UTC(year, month - 1, day, hour, minute, second)
  const check = new Date(utc)
  if (
    month < 1 ||
    month > 12 ||
    day < 1 ||
    day > 31 ||
    hour > 23 ||
    minute > 59 ||
    second > 59 ||
    check.getUTCFullYear() !== year ||
    check.getUTCMonth() !== month - 1 ||
    check.getUTCDate() !== day ||
    check.getUTCHours() !== hour ||
    check.getUTCMinutes() !== minute ||
    check.getUTCSeconds() !== second
  ) {
    throw new Error('BCD 时间字段非法')
  }
  return new Date(utc - SHANGHAI_OFFSET_MS).toISOString()
}

function encodeBcdTime(target: Uint8Array, offset: number, date: Date): void {
  const shanghai = new Date(date.getTime() + SHANGHAI_OFFSET_MS)
  const digits = [
    shanghai.getUTCFullYear() % 100,
    shanghai.getUTCMonth() + 1,
    shanghai.getUTCDate(),
    shanghai.getUTCHours(),
    shanghai.getUTCMinutes(),
    shanghai.getUTCSeconds(),
  ]
  digits.forEach((value, index) => {
    target[offset + index] = ((Math.floor(value / 10) << 4) | (value % 10)) & 0xff
  })
}

function decodeLocation(body: Uint8Array): NonNullable<DecodeResult['location']> {
  if (body.length < 28) {
    throw new Error('0x0200 位置汇报消息体至少需要 28 字节')
  }
  const view = new DataView(body.buffer, body.byteOffset, body.byteLength)
  const alarmFlags = view.getInt32(0)
  const statusFlags = view.getInt32(4)
  const latitude = view.getInt32(8) / 1_000_000
  const longitude = view.getInt32(12) / 1_000_000
  const altitudeMeters = view.getUint16(16)
  const speedKph = view.getUint16(18) / 10
  const directionDegrees = view.getUint16(20)
  const reportedAt = decodeBcdTime(body, 22)
  const alarmBits = ALARM_BITS.filter((_, index) => (alarmFlags & (1 << index)) !== 0)
  return {
    alarmFlags,
    statusFlags,
    latitude,
    longitude,
    altitudeMeters,
    speedKph,
    directionDegrees,
    reportedAt,
    positioned: (statusFlags & 0x02) !== 0,
    alarmBits,
  }
}

export function decodeJt808Hex(hex: string): DecodeResult {
  const frame = decodeFrame(hexToBytes(hex))
  return {
    messageId: frame.messageId,
    messageIdHex: `0x${frame.messageId.toString(16).padStart(4, '0').toUpperCase()}`,
    terminalId: frame.terminalId,
    serialNumber: frame.serialNumber,
    bodyLength: frame.body.length,
    bodyHex: bytesToHex(frame.body),
    location: frame.messageId === 0x0200 ? decodeLocation(frame.body) : null,
  }
}

export function sampleJt808Hex(date = new Date()): string {
  const body = new Uint8Array(28)
  const view = new DataView(body.buffer)
  view.setInt32(0, 0x00000002)
  view.setInt32(4, 0x00000003)
  view.setInt32(8, Math.round(30.9132 * 1_000_000))
  view.setInt32(12, Math.round(121.8865 * 1_000_000))
  view.setUint16(16, 12)
  view.setUint16(18, 478)
  view.setUint16(20, 180)
  encodeBcdTime(body, 22, date)
  return bytesToHex(
    encodeFrame({
      messageId: 0x0200,
      terminalId: '013800000001',
      serialNumber: 42,
      body,
    }),
  )
}
