import {
  request
} from '../../utils/request.js';
// AI 智能对话（家属端）
export const aiChat = (params) =>
  request({
    url: '/ai/chat',
    method: 'post',
    params,
  });
