# Spec Sentinel Report

**Spec:** `docs/plans/auth-jwt/2026-09-21-spec.md`
**Date:** 2026-09-21
**Status:** ⚠️ Warnings (Proceed with Caution)

---

## Findings

### Warnings

| # | Category | Finding | Risk | Recommendation |
|---|----------|---------|------|----------------|
| 1 | Schema/migration | Spec thêm `google_subject` nhưng repository chưa cấu hình Flyway/Liquibase; `ddl-auto=update` không nên là chiến lược migration production. | Medium | Plan phải có task migration/schema rõ ràng và xác định cách vận hành trước deploy. |
| 2 | Email authority | `email_verified=true` không đồng nghĩa Google luôn là bên sở hữu email đối với mọi email bên thứ ba không phải Gmail/Workspace. | Medium | Spec đã giới hạn auto-link lần đầu vào Gmail hoặc Google Workspace có `hd`; email bên thứ ba cần flow link/challenge riêng ngoài scope. |
| 3 | Frontend configuration | Cần định nghĩa UI khi `VITE_GOOGLE_CLIENT_ID` thiếu hoặc Google GIS script không tải được. | Low | Ẩn/disable Google button và hiển thị lỗi thân thiện; không gửi request với credential rỗng. |
| 4 | Dependency management | Version cụ thể của Google Java API Client chưa được chốt. | Low | Task đầu tiên của plan phải xác định dependency tương thích Java 21/Spring Boot 3.5 và pin version trong `pom.xml`. |
| 5 | Verification coverage | Backend có test tối thiểu; frontend chưa có test runner cho Login. | Low | Giữ lint/build và manual acceptance checklist; không thêm test framework mới trong scope này. |

## Cross-Impact Analysis

| Dimension | Finding | Risk Level | Recommendation |
|-----------|---------|------------|----------------|
| **Shared Logic** | `AuthService`/`AuthServiceImpl`/`AuthController` và frontend `authThunk`/`Login`/`App` cùng nằm trên auth flow. | 🟡 Medium | Tách helper hoàn tất đăng nhập/điều hướng khỏi Google callback và giữ contract `AuthResponse`. |
| **Data/State** | Thêm `users.google_subject` nullable/unique; cập nhật `lastLogin` và refresh token Redis. | 🟡 Medium | Có migration trước deploy; không lưu Google credential; giữ soft-delete restriction. |
| **API Contracts** | Thêm public `POST /api/v1/auth/google`; không đổi field login/password. | 🟡 Medium | Validate DTO chỉ nhận `credential`, trả lỗi theo `ApiResponse`/`ErrorCode`. |
| **Flow Integrity** | GIS callback → thunk → verifier → subject/email lookup → JWT/cookie → role navigation/shift. | 🟡 Medium | Test invalid token, unknown user, non-authoritative email, inactive store và callback failure. |
| **Cross-Cutting** | OAuth verification, CORS, environment config, origin registration và schema deployment là điểm nhạy cảm. | 🟡 Medium | Verify audience/issuer/expiry/signature/email policy; không log credential; document env/origin/migration. |

## Instruction Compliance

| Dimension | Verdict | Deviation (if any) | Recommendation |
|-----------|---------|-------------------|----------------|
| **Conventions** | ✅ | Naming/layer placement theo Controller → Service → Repository/config. | — |
| **Architecture** | ✅ | Giữ JWT stateless, DTO boundary và HttpOnly refresh cookie. | — |
| **Testing** | ⚠️ | Frontend chưa có automated component test convention; backend test coverage tối thiểu. | Plan phải có backend auth tests và frontend lint/build/manual acceptance. |

## Decision Notes

- Không phát hiện blocker về API boundary hoặc role authorization.
- Identity warning đã được xử lý bằng `google_subject`; email chỉ dùng bootstrap liên kết lần đầu với Gmail/Google Workspace authoritative.
- Migration/schema strategy là điều kiện cần trong implementation plan.
- Google hướng dẫn xác minh ID token bằng thư viện server-side, kiểm tra chữ ký, audience, issuer và expiry; `sub` là định danh Google ổn định. Tham khảo: https://developers.google.com/identity/gsi/web/guides/verify-google-id-token
