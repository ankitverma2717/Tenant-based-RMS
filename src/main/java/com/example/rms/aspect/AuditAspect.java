package com.example.rms.aspect;

import com.example.rms.model.enums.AuditAction;
import com.example.rms.service.AuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;

/**
 * Aspect for automatic audit logging of annotated methods
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

    private final AuditLogService auditLogService;

    @AfterReturning(pointcut = "@annotation(com.example.rms.aspect.Auditable)", returning = "result")
    public void auditMethod(JoinPoint joinPoint, Object result) {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            Auditable auditable = method.getAnnotation(Auditable.class);

            if (auditable != null) {
                AuditAction action = auditable.action();
                String entityType = auditable.entityType();

                // Get user ID from security context
                Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
                Long userId = null;
                if (authentication != null && authentication.getPrincipal() instanceof Long) {
                    userId = (Long) authentication.getPrincipal();
                }

                // Get tenant ID from method arguments (assuming it's passed as parameter)
                Long tenantId = extractTenantId(joinPoint.getArgs());

                // Get entity ID from the result or arguments
                Long entityId = extractEntityId(result, joinPoint.getArgs());

                // Get IP address from request
                String ipAddress = getClientIpAddress();

                // Build details
                String details = buildDetails(joinPoint, result);

                if (userId != null && tenantId != null) {
                    auditLogService.logAction(userId, tenantId, action, entityType, entityId, details, ipAddress);
                    log.debug("Audit logged: {} on {} by user {}", action, entityType, userId);
                }
            }
        } catch (Exception e) {
            log.error("Error in audit logging", e);
        }
    }

    private Long extractTenantId(Object[] args) {
        // Look for Long parameter named tenantId (typically second parameter in our services)
        if (args != null && args.length > 1) {
            for (Object arg : args) {
                if (arg instanceof Long) {
                    return (Long) arg;
                }
            }
        }
        return null;
    }

    private Long extractEntityId(Object result, Object[] args) {
        // Try to extract ID from result if it has getId() method
        if (result != null) {
            try {
                Method getIdMethod = result.getClass().getMethod("getId");
                Object id = getIdMethod.invoke(result);
                if (id instanceof Long) {
                    return (Long) id;
                }
            } catch (Exception e) {
                // Ignore, try arguments
            }
        }

        // Try to extract from first Long argument (typically the entity ID)
        if (args != null && args.length > 0 && args[0] instanceof Long) {
            return (Long) args[0];
        }

        return null;
    }

    private String getClientIpAddress() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            String xForwardedFor = request.getHeader("X-Forwarded-For");
            if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
                return xForwardedFor.split(",")[0].trim();
            }
            return request.getRemoteAddr();
        }
        return "Unknown";
    }

    private String buildDetails(JoinPoint joinPoint, Object result) {
        StringBuilder details = new StringBuilder();
        details.append("Method: ").append(joinPoint.getSignature().getName());

        if (result != null) {
            details.append(", Result: ").append(result.getClass().getSimpleName());
        }

        return details.toString();
    }
}
