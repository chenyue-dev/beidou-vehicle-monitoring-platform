import type { Alarm, AlarmLevel, AlarmStatus, Vehicle } from '../types'

export function createSeedVehicles(now = new Date()): Vehicle[] {
  const nowIso = now.toISOString()
  const offlineAt = new Date(now.getTime() - 2 * 60 * 60 * 1000).toISOString()
  const maintenanceAt = new Date(now.getTime() - 26 * 60 * 60 * 1000).toISOString()
  const seed = (
    id: string,
    plateNo: string,
    vehicleName: string,
    vehicleType: string,
    edition: Vehicle['edition'],
    status: Vehicle['status'],
    driverName: string,
    latitude: number,
    longitude: number,
    speedKph: number,
    riskLevel: Vehicle['riskLevel'],
    terminalId: string,
  ): Vehicle => ({
    id,
    plateNo,
    vehicleName,
    vehicleType,
    terminalId,
    edition,
    status,
    driverName,
    latitude,
    longitude,
    speedKph,
    lastSeenAt:
      status === 'OFFLINE' ? offlineAt : status === 'MAINTENANCE' ? maintenanceAt : nowIso,
    riskLevel,
    online: status === 'ONLINE' || status === 'IDLE',
  })

  return [
    seed('veh-001', '沪A·Q5801', '临港环卫 01', 'SWEEPER', 'PARK', 'ONLINE', '陈立', 30.9132, 121.8865, 24.2, 'NORMAL', '013800000001'),
    seed('veh-002', '沪A·F2108', '消防执勤车', 'FIRE_TRUCK', 'PARK', 'IDLE', '王海', 30.9001, 121.9028, 0, 'NORMAL', '013800000002'),
    seed('veh-003', '场内•A-017', '智能叉车 017', 'FORKLIFT', 'PARK', 'ONLINE', '刘峰', 30.9065, 121.9181, 8.2, 'NORMAL', '013800000003'),
    seed('veh-004', '沪B·E7026', '高空作业车', 'ENGINEERING', 'PARK', 'ONLINE', '周凯', 30.8975, 121.8842, 18.6, 'WATCH', '013800000004'),
    seed('veh-005', '沪A·P0317', '园区巡逻 03', 'PATROL', 'PARK', 'ONLINE', '孙宇', 30.9212, 121.9077, 16.4, 'NORMAL', '013800000005'),
    seed('veh-006', '沪D·T8802', '危险品运输 02', 'DANGEROUS_GOODS', 'REGULATED', 'ONLINE', '赵斌', 30.9082, 121.8731, 47.8, 'HIGH', '013800000006'),
    seed('veh-007', '沪D·B6819', '通勤班车 19', 'PASSENGER_BUS', 'REGULATED', 'ONLINE', '林杰', 30.9254, 121.8923, 32.1, 'NORMAL', '013800000007'),
    seed('veh-008', '沪A·Q7331', '临港环卫 02', 'SWEEPER', 'PARK', 'OFFLINE', '许明', 30.8822, 121.9233, 0, 'NORMAL', '013800000008'),
    seed('veh-009', '沪B·E1920', '道路工程车', 'ENGINEERING', 'PARK', 'ONLINE', '钱伟', 30.8931, 121.9112, 21.5, 'NORMAL', '013800000009'),
    seed('veh-010', '场内•A-023', '智能叉车 023', 'FORKLIFT', 'PARK', 'MAINTENANCE', '李涛', 30.918, 121.8994, 0, 'NORMAL', '013800000010'),
    seed('veh-011', '沪D·T2306', '危险品运输 06', 'DANGEROUS_GOODS', 'REGULATED', 'ONLINE', '郑超', 30.9302, 121.8806, 38.7, 'WATCH', '013800000011'),
    seed('veh-012', '沪A·F9902', '应急消防备勤', 'FIRE_TRUCK', 'PARK', 'ONLINE', '何军', 30.9044, 121.931, 12, 'NORMAL', '013800000012'),
  ]
}

interface AlarmSeed {
  id: string
  vehicleId: string
  type: string
  level: AlarmLevel
  status: AlarmStatus
  summary: string
  minutesAgo: number
  assignee: string | null
}

const ALARM_SEEDS: AlarmSeed[] = [
  {
    id: 'alm-001',
    vehicleId: 'veh-006',
    type: 'SPEEDING',
    level: 'CRITICAL',
    status: 'OPEN',
    summary: '车辆速度 47.8 km/h，超过危险品运输限速',
    minutesAgo: 12,
    assignee: null,
  },
  {
    id: 'alm-002',
    vehicleId: 'veh-004',
    type: 'GEOFENCE',
    level: 'HIGH',
    status: 'OPEN',
    summary: '车辆进入高空作业禁行区',
    minutesAgo: 38,
    assignee: null,
  },
  {
    id: 'alm-003',
    vehicleId: 'veh-007',
    type: 'FATIGUE',
    level: 'HIGH',
    status: 'ACKNOWLEDGED',
    summary: '连续驾驶 4 小时 06 分',
    minutesAgo: 95,
    assignee: 'admin',
  },
  {
    id: 'alm-004',
    vehicleId: 'veh-011',
    type: 'PARKING_TIMEOUT',
    level: 'MEDIUM',
    status: 'RESOLVED',
    summary: '危险品车辆在非指定区域停留 22 分钟',
    minutesAgo: 180,
    assignee: 'admin',
  },
  {
    id: 'alm-005',
    vehicleId: 'veh-008',
    type: 'DEVICE_OFFLINE',
    level: 'MEDIUM',
    status: 'OPEN',
    summary: '车载终端离线超过 10 分钟',
    minutesAgo: 240,
    assignee: null,
  },
  {
    id: 'alm-006',
    vehicleId: 'veh-001',
    type: 'GEOFENCE',
    level: 'LOW',
    status: 'RESOLVED',
    summary: '车辆驶出作业路线 180 米',
    minutesAgo: 360,
    assignee: 'admin',
  },
  {
    id: 'alm-007',
    vehicleId: 'veh-003',
    type: 'SPEEDING',
    level: 'MEDIUM',
    status: 'RESOLVED',
    summary: '场内叉车速度超过 12 km/h',
    minutesAgo: 480,
    assignee: 'admin',
  },
  {
    id: 'alm-008',
    vehicleId: 'veh-005',
    type: 'PARKING_TIMEOUT',
    level: 'LOW',
    status: 'RESOLVED',
    summary: '巡逻车异常停留 18 分钟',
    minutesAgo: 660,
    assignee: 'admin',
  },
]

export function createSeedAlarms(vehicles: Vehicle[], now = new Date()): Alarm[] {
  const vehicleById = new Map(vehicles.map((vehicle) => [vehicle.id, vehicle]))
  const handlingNotes: Record<string, string> = {
    'alm-003': '已电话通知司机，安排下一服务区休息',
    'alm-004': '已核实为非指定区域临时停靠，已通知驾驶员驶离',
    'alm-006': '已核实为临时绕行，现场已引导返回路线',
    'alm-007': '已提醒场站限速 12 km/h',
    'alm-008': '已通知巡逻班组驶离',
  }
  return ALARM_SEEDS.map((item) => {
    const vehicle = vehicleById.get(item.vehicleId)
    const occurredAt = new Date(now.getTime() - item.minutesAgo * 60 * 1000)
    return {
      id: item.id,
      vehicleId: item.vehicleId,
      vehiclePlate: vehicle?.plateNo ?? item.vehicleId,
      vehicleName: vehicle?.vehicleName ?? '',
      type: item.type,
      level: item.level,
      status: item.status,
      summary: item.summary,
      occurredAt: occurredAt.toISOString(),
      assignee: item.assignee,
      handledAt:
        item.status === 'OPEN'
          ? null
          : new Date(occurredAt.getTime() + 8 * 60 * 1000).toISOString(),
      source: 'PLATFORM_RULE',
      handlingNote: handlingNotes[item.id] ?? null,
    }
  })
}
