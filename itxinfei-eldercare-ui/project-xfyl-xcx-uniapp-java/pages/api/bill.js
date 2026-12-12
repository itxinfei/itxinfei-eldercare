import {
	request
} from '../../utils/request.js';

// 订单列表
export const getBillList = (params) =>
	request({
		url: '/bill/page/',
		method: 'get',
		params,
	});
// 订单详情（后端详情接口为 /bill/detail/{id}，与分页等单段端点区分，避免鉴权通配过宽）
export const getBillDetail = (id) =>
	request({
		url: `/bill/detail/${id}`,
		method: 'get'
	});
// 支付
export const billPay = (params) =>
	request({
		url: `/bill`,
		method: 'put',
		params
	});
