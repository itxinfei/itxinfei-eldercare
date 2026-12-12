package com.itxinfei.eldercare.security;

import cn.hutool.core.collection.CollUtil;
import com.itxinfei.eldercare.entity.MemberElder;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.MemberElderMapper;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 老人数据归属校验器（小程序 C 端专用）。
 *
 * <p>修改点：本类为本次安全整改新增。整改前，C 端多个接口（账单、健康监测、护理记录等）
 * 直接信任前端传入的 {@code elderId}，只要携带任意合法登录态即可查看**任意老人**的
 * 账单金额、体征数据、护理记录等敏感隐私信息（典型 IDOR 越权）。
 *
 * <p>本类统一提供「当前登录会员是否已绑定该老人」的判定与断言，
 * 各 C 端接口在使用 elderId 之前必须调用，从而把归属校验从「各处零散、易漏」
 * 收敛为「单一可信入口」。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Component
public class ElderOwnershipGuard {

    @Resource
    private MemberElderMapper memberElderMapper;

    /**
     * 获取当前登录会员已绑定的全部老人 id。
     *
     * @return 老人 id 列表，未绑定任何老人时返回空列表（不返回 null）
     * @throws BaseException 当前无登录态时抛出
     */
    public List<Long> currentOwnedElderIds() {
        Long memberId = currentMemberId();
        List<MemberElder> list = memberElderMapper.listByMemberId(memberId);
        if (CollUtil.isEmpty(list)) {
            return Collections.emptyList();
        }
        return list.stream()
                .map(MemberElder::getElderId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 判定当前登录会员是否绑定了指定老人。
     *
     * @param elderId 老人 id
     * @return true 表示已绑定
     */
    public boolean owns(Long elderId) {
        if (elderId == null) {
            return false;
        }
        return currentOwnedElderIds().contains(elderId);
    }

    /**
     * 断言当前登录会员拥有该老人的数据访问权，否则抛出业务异常。
     *
     * @param elderId 老人 id
     * @throws BaseException 未登录、elderId 为空或未绑定该老人时抛出
     */
    public void assertOwns(Long elderId) {
        if (elderId == null) {
            throw new BaseException("缺少老人信息，无法查询");
        }
        if (!owns(elderId)) {
            log.warn("拦截越权访问老人数据：memberId={}, 请求 elderId={}", currentMemberId(), elderId);
            throw new BaseException("无权查看该老人的信息");
        }
    }

    /**
     * 归一化 elderId：
     * <ul>
     *   <li>前端传了 elderId：校验归属后原样返回；</li>
     *   <li>前端未传 elderId：返回当前会员绑定的老人 id 列表，供上层按「仅本人家人」范围过滤。</li>
     * </ul>
     * 用于分页列表类接口，避免「不传 elderId 就返回全量数据」的越权。
     *
     * @param elderId 前端传入的老人 id，可为 null
     * @return 允许访问的老人 id 列表，空列表表示当前会员未绑定任何老人
     */
    public List<Long> resolveAccessibleElderIds(Long elderId) {
        List<Long> owned = currentOwnedElderIds();
        if (elderId == null) {
            return owned;
        }
        if (!owned.contains(elderId)) {
            log.warn("拦截越权访问老人数据：memberId={}, 请求 elderId={}", currentMemberId(), elderId);
            throw new BaseException("无权查看该老人的信息");
        }
        return Collections.singletonList(elderId);
    }

    /**
     * 获取当前登录会员 id。
     *
     * @return 会员 id
     * @throws BaseException 无登录态时抛出
     */
    private Long currentMemberId() {
        Long memberId = UserThreadLocal.getUserId();
        if (memberId == null) {
            throw new BaseException("未登录，无法访问该资源");
        }
        return memberId;
    }
}
