import * as echarts from 'echarts/core'

export const LIGHT_CHART_COLORS = {
  textColor: 'rgba(0, 0, 0, 0.9)',
  placeholderColor: 'rgba(0, 0, 0, 0.35)',
  borderColor: '#dcdcdc',
  containerColor: '#fff'
}

export const DARK_CHART_COLORS = {
  textColor: 'rgba(255, 255, 255, 0.9)',
  placeholderColor: 'rgba(255, 255, 255, 0.35)',
  borderColor: '#5e5e5e',
  containerColor: '#242424'
}

// /** 图表颜色 */
export function getChartListColor(): Array<string> {
  // 石板蓝灰系（方案 A）：主色蓝 + 中性灰蓝，语义色克制点缀
  const res = [
    '#2563EB',
    '#60A5FA',
    '#93C5FD',
    '#16A34A',
    '#D97706',
    '#DC2626',
    '#8B5CF6',
    '#64748B'
  ]
  return res
}

// /**
//  * 更改图表主题颜色
//  *
//  * @export
//  * @param {Array<string>} chartsList
//  * @param {string} theme
//  */
export function changeChartsTheme(chartsList: echarts.EChartsType[]): void {
  if (chartsList && chartsList.length) {
    const chartChangeColor = getChartListColor()

    for (let index = 0; index < chartsList.length; index++) {
      const elementChart = chartsList[index]

      if (elementChart) {
        const optionVal = elementChart.getOption()

        // 更改主题颜色
        optionVal.color = chartChangeColor

        elementChart.setOption(optionVal, true)
      }
    }
  }
}
