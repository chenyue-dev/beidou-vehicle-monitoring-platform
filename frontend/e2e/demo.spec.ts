import { expect, test } from '@playwright/test'

test.describe('GitHub Pages static demo', () => {
  test('login, dashboard, fleet, tracks, alarms and protocol lab work without an API', async ({
    page,
  }) => {
    const apiRequests: string[] = []
    page.on('request', (request) => {
      if (new URL(request.url()).pathname.startsWith('/api/')) {
        apiRequests.push(request.url())
      }
    })

    await page.goto('login')
    await expect(page.getByText('当前为在线前端演示')).toBeVisible()
    await page.locator("input[autocomplete='username']").fill('admin')
    await page.locator("input[autocomplete='current-password']").fill('demo123')
    await page.locator('button.login-submit').click()

    await expect(page).toHaveURL(/\/beidou-vehicle-monitoring-platform\/$/)
    await expect(page.getByRole('heading', { name: '车辆运行指挥中心' })).toBeVisible()
    await expect(page.getByText('演示实时已连接')).toBeVisible()
    await expect(page.locator('.metric-card').first()).toContainText('12')

    await page.goto('fleet')
    await expect(page.locator('.el-table__body tbody tr')).toHaveCount(12)
    await expect(page.locator('.fleet-table-panel')).toContainText('013800000001')
    await page.getByRole('button', { name: '更换终端' }).first().click()
    const messageBox = page.locator('.el-message-box')
    await expect(messageBox).toBeVisible()
    await messageBox.locator('.el-message-box__input input').fill('013800000099')
    await messageBox.getByRole('button', { name: '保存' }).click()
    await expect(page.locator('.fleet-table-panel')).toContainText('013800000099')

    await page.goto('tracks')
    await page.getByRole('button', { name: '查询轨迹' }).click()
    await expect(page.locator('.track-summary-strip')).toBeVisible()
    const pointCountText = await page.locator('.track-summary-strip > div').nth(1).innerText()
    expect(Number(pointCountText.match(/\d+/)?.[0] ?? '0')).toBeGreaterThan(0)

    await page.goto('alarms')
    await expect(page.locator('.alarm-summary-grid')).toBeVisible()
    await expect(page.locator('.alarm-table-panel')).toContainText('DEMO MEMORY · NO SERVER AUDIT')
    await expect(page.locator('.alarm-table-panel')).toContainText('平台规则')
    const openBefore = await page.locator('.summary-strip.critical strong').innerText()
    await page.getByRole('button', { name: '完成处置' }).first().click()
    const promptBox = page.locator('.el-message-box')
    await expect(promptBox).toBeVisible()
    await promptBox.locator('textarea').fill('已电话联系司机，现场整改完成')
    await promptBox.getByRole('button', { name: '完成处置' }).click()
    await expect(page.locator('.summary-strip.critical strong')).not.toHaveText(openBefore)
    await expect(page.locator('.audit-panel')).toContainText('已电话联系司机，现场整改完成')

    await page.goto('settings')
    await expect(page.getByRole('heading', { name: '报警阈值配置' })).toBeVisible()
    await page.locator('input[type="number"]').first().fill('18')
    await page.getByRole('button', { name: '保存并生效' }).click()
    await expect(page.locator('.settings-footer')).toContainText('修改人：admin')

    await page.goto('protocol')
    await expect(page.locator('.protocol-message-head')).toContainText('0x0200')
    await expect(page.locator('.location-decoded')).toContainText('30.913200')

    expect(apiRequests).toEqual([])
  })

  test('alarm drill simulates terminal SOS and offline without an API', async ({ page }) => {
    const apiRequests: string[] = []
    page.on('request', (request) => {
      if (new URL(request.url()).pathname.startsWith('/api/')) {
        apiRequests.push(request.url())
      }
    })

    await page.goto('login')
    await page.locator("input[autocomplete='username']").fill('admin')
    await page.locator("input[autocomplete='current-password']").fill('demo123')
    await page.locator('button.login-submit').click()
    await expect(page).toHaveURL(/\/beidou-vehicle-monitoring-platform\/$/)

    await page.goto('alarms')
    await expect(page.getByText('报警演练控制台')).toBeVisible()

    await page.getByRole('button', { name: '紧急报警 SOS' }).click()
    await expect(page.locator('.alarm-table-panel')).toContainText(
      '终端主动上报：紧急报警（演练模拟）',
    )
    await expect(page.locator('.audit-panel')).toContainText('演练模拟终端报警：紧急报警')

    await page.getByRole('button', { name: '模拟设备离线' }).click()
    await expect(page.locator('.alarm-table-panel')).toContainText(
      '车载终端离线超过 10 分钟（演练模拟）',
    )
    await expect(page.locator('.audit-panel')).toContainText('演练模拟设备离线')

    expect(apiRequests).toEqual([])
  })
})
