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
    const openBefore = await page.locator('.summary-strip.critical strong').innerText()
    await page.getByRole('button', { name: '完成处置' }).first().click()
    await expect(page.locator('.summary-strip.critical strong')).not.toHaveText(openBefore)

    await page.goto('protocol')
    await expect(page.locator('.protocol-message-head')).toContainText('0x0200')
    await expect(page.locator('.location-decoded')).toContainText('30.913200')

    expect(apiRequests).toEqual([])
  })
})
