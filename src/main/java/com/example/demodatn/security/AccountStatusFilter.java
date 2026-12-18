package com.example.demodatn.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

// Lớp xử lý chức năng: AccountStatusFilter
public class AccountStatusFilter extends OncePerRequestFilter {
    private final UserDetailsServiceImpl users;
    public AccountStatusFilter(UserDetailsServiceImpl users) { this.users=users; }
    // Xử lý chức năng not filter
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.startsWith("/api/stock/")
                || path.startsWith("/ws/")
                || path.startsWith("/css/")
                || path.startsWith("/js/")
                || path.startsWith("/anh/")
                || path.startsWith("/images/")
                || path.startsWith("/uploads/")
                || path.equals("/favicon.ico");
    }

    // Xử lý chức năng filter internal
    @Override
    protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
            throws ServletException,IOException {
        var auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth!=null && auth.getPrincipal() instanceof CustomUserDetails) {
            boolean enabled;
            CustomUserDetails fresh=null;
            try { fresh=(CustomUserDetails)users.loadUserByUsername(auth.getName()); enabled=fresh.isEnabled(); }
            catch(UsernameNotFoundException ex) { enabled=false; }
            if(!enabled) {
                SecurityContextHolder.clearContext();
                HttpSession session=request.getSession(false);
                if(session!=null)session.invalidate();
                response.sendRedirect(request.getContextPath()+"/login?disabled");
                return;
            }
            if(fresh!=null&&!new java.util.HashSet<>(auth.getAuthorities()).equals(new java.util.HashSet<>(fresh.getAuthorities()))) {
                var updated=org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(fresh,null,fresh.getAuthorities());
                updated.setDetails(auth.getDetails());SecurityContextHolder.getContext().setAuthentication(updated);
            }
            String path=request.getRequestURI().substring(request.getContextPath().length());
            boolean allowed=path.equals("/account/change-required") || path.equals("/forgot-password") || path.equals("/reset-password") || path.equals("/logout") || path.equals("/error")
                || request.getMethod().equals("GET") && (path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/anh/") || path.startsWith("/images/"));
            if(fresh!=null && fresh.isMustChangePassword() && !allowed) {
                response.setStatus(request.getMethod().equals("GET")?302:303);
                response.setHeader("Location",request.getContextPath()+"/account/change-required");return;
            }
        }
        chain.doFilter(request,response);
    }
}
