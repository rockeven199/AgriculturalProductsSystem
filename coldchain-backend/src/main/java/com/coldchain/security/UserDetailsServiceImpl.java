package com.coldchain.security;

import com.coldchain.entity.SysUser;
import com.coldchain.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {
    private final SysUserMapper sysUserMapper;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser u = sysUserMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getUsername, username));
        if (u == null) {
            log.warn("用户不存在: {}", username);
            throw new UsernameNotFoundException("用户不存在");
        }
        log.debug("查到用户: username={}, role={}", u.getUsername(), u.getRole());
        return new SecurityUser(u.getId(), u.getUsername(), u.getPassword(), u.getRealName(), u.getRole());
    }

    /**
     * 按主键加载用户，用于 JWT 鉴权时回查用户状态与最新角色
     */
    public SecurityUser loadById(Long id) {
        SysUser u = sysUserMapper.selectById(id);
        if (u == null) {
            log.warn("令牌对应的用户不存在: id={}", id);
            throw new UsernameNotFoundException("用户不存在");
        }
        return new SecurityUser(u.getId(), u.getUsername(), u.getPassword(), u.getRealName(), u.getRole());
    }
}
