package com.company.pms.attachment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.company.pms.attachment.domain.Attachment;
import com.company.pms.attachment.dto.AttachmentDownload;
import com.company.pms.attachment.dto.AttachmentDto;
import com.company.pms.attachment.mapper.AttachmentMapper;
import com.company.pms.audit.service.AuditService;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.dto.UserRef;
import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.milestone.domain.Milestone;
import com.company.pms.milestone.mapper.MilestoneMapper;
import com.company.pms.project.domain.Project;
import com.company.pms.security.ProjectAccessService;
import com.company.pms.security.SecurityUtils;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.InvalidPathException;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.tika.Tika;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class AttachmentService {

    private static final Tika TIKA = new Tika();

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "png", "jpg", "jpeg", "txt", "md", "zip");

    private static final Set<String> ALLOWED_MIME = Set.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "image/png",
            "image/jpeg",
            "text/plain",
            "text/markdown",
            "text/x-web-markdown",
            "text/x-markdown",
            "application/x-tika-msoffice",
            "application/x-tika-ooxml",
            "application/zip",
            "application/x-zip-compressed");

    private final AttachmentMapper attachmentMapper;
    private final MilestoneMapper milestoneMapper;
    private final ProjectAccessService accessService;
    private final FileStorage storageService;
    private final UserMapper userMapper;
    private final AuditService auditService;
    private final Clock clock;

    @Value("${app.upload-max-mb}")
    private int uploadMaxMb;

    @Transactional
    public AttachmentDto upload(Long milestoneId, MultipartFile file) {
        Milestone milestone = milestoneMapper.selectById(milestoneId);
        if (milestone == null) {
            throw BizException.notFound("节点不存在");
        }
        Project project = accessService.requireProject(milestone.getProjectId());
        if (!accessService.canRead(project)) {
            throw BizException.notFound("节点不存在");
        }
        if (!accessService.canReportOnMilestone(project, milestone)) {
            throw BizException.forbidden("无权上传该节点的附件");
        }
        if (ProjectStatus.ARCHIVED.name().equals(project.getStatus())) {
            throw BizException.badRequest("归档项目不可修改");
        }
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("请选择要上传的文件");
        }
        long maxBytes = (long) uploadMaxMb * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new BizException(HttpStatus.PAYLOAD_TOO_LARGE, ErrorCodes.FILE_TOO_LARGE,
                    "文件不能超过 " + uploadMaxMb + "MB");
        }

        String originalName = sanitizeFileName(file.getOriginalFilename());
        String extension = extensionOf(originalName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ErrorCodes.UNSUPPORTED_FILE_TYPE,
                    "不支持的文件类型");
        }
        String detectedType;
        try (InputStream in = file.getInputStream()) {
            detectedType = TIKA.detect(in, originalName);
        } catch (IOException ex) {
            throw BizException.badRequest("无法读取上传文件");
        }
        if (!ALLOWED_MIME.contains(detectedType)) {
            throw new BizException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ErrorCodes.UNSUPPORTED_FILE_TYPE,
                    "文件真实类型不支持: " + detectedType);
        }

        String sha256;
        try {
            sha256 = sha256(file);
        } catch (IOException | NoSuchAlgorithmException ex) {
            throw BizException.badRequest("无法计算文件摘要");
        }

        String objectKey = project.getId() + "/" + milestoneId + "/"
                + UUID.randomUUID().toString().replace("-", "") + "." + extension;
        try (InputStream in = file.getInputStream()) {
            storageService.put(objectKey, in, file.getSize(), detectedType);
        } catch (IOException ex) {
            throw BizException.badRequest("无法读取上传文件");
        }

        Attachment attachment = new Attachment();
        attachment.setMilestoneId(milestoneId);
        attachment.setFileName(originalName);
        attachment.setObjectKey(objectKey);
        attachment.setContentType(detectedType);
        attachment.setSizeBytes(file.getSize());
        attachment.setSha256(sha256);
        attachment.setUploadedBy(SecurityUtils.currentUserId());
        try {
            attachmentMapper.insert(attachment);
        } catch (RuntimeException ex) {
            storageService.remove(objectKey);
            throw ex;
        }
        User uploader = userMapper.selectById(attachment.getUploadedBy());
        return new AttachmentDto(attachment.getId(), attachment.getFileName(), attachment.getContentType(),
                attachment.getSizeBytes(), uploader == null ? null
                : new UserRef(uploader.getId(), uploader.getDisplayName()), attachment.getCreatedAt());
    }

    public AttachmentDownload download(Long id) {
        Attachment attachment = requireAttachment(id);
        Milestone milestone = milestoneMapper.selectById(attachment.getMilestoneId());
        if (milestone == null) {
            throw BizException.notFound("附件不存在");
        }
        Project project = accessService.requireProject(milestone.getProjectId());
        if (!accessService.canRead(project)) {
            throw BizException.notFound("附件不存在");
        }
        var response = storageService.get(attachment.getObjectKey());
        return new AttachmentDownload(attachment.getFileName(), attachment.getContentType(),
                attachment.getSizeBytes(), response);
    }

    @Transactional
    public void delete(Long id) {
        Attachment attachment = requireAttachment(id);
        Milestone milestone = milestoneMapper.selectById(attachment.getMilestoneId());
        if (milestone == null) {
            throw BizException.notFound("附件不存在");
        }
        Project project = accessService.requireProject(milestone.getProjectId());
        if (!accessService.canRead(project)) {
            throw BizException.notFound("附件不存在");
        }
        if (ProjectStatus.ARCHIVED.name().equals(project.getStatus())) {
            throw BizException.badRequest("归档项目不可修改");
        }
        boolean uploader = Objects.equals(attachment.getUploadedBy(), SecurityUtils.currentUserId());
        if (!accessService.canReportOnMilestone(project, milestone) && !uploader) {
            throw BizException.forbidden("无权删除该附件");
        }
        // 软删除：保留存储对象与数据行，可由回收站恢复
        attachmentMapper.update(null, new LambdaUpdateWrapper<Attachment>()
                .eq(Attachment::getId, id)
                .set(Attachment::getDeletedAt, OffsetDateTime.now(clock)));
        auditService.record("ATTACHMENT_DELETED", AuditService.ATTACHMENT, id,
                Map.of("fileName", attachment.getFileName(),
                        "milestoneId", attachment.getMilestoneId()),
                null);
    }

    public List<AttachmentDto> listForMilestone(Long milestoneId) {
        List<Attachment> attachments = attachmentMapper.selectList(new LambdaQueryWrapper<Attachment>()
                .eq(Attachment::getMilestoneId, milestoneId)
                .isNull(Attachment::getDeletedAt)
                .orderByAsc(Attachment::getCreatedAt));
        Map<Long, User> users = loadUsers(attachments.stream().map(Attachment::getUploadedBy)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        return attachments.stream().map(a -> {
            User user = users.get(a.getUploadedBy());
            return new AttachmentDto(a.getId(), a.getFileName(), a.getContentType(), a.getSizeBytes(),
                    user == null ? null : new UserRef(user.getId(), user.getDisplayName()), a.getCreatedAt());
        }).toList();
    }

    /** 节点进回收站时，其附件一并软删除；存储对象保留，供恢复使用。 */
    public void softDeleteForMilestone(Long milestoneId, OffsetDateTime at) {
        attachmentMapper.update(null, new LambdaUpdateWrapper<Attachment>()
                .eq(Attachment::getMilestoneId, milestoneId)
                .isNull(Attachment::getDeletedAt)
                .set(Attachment::getDeletedAt, at));
    }

    /** 节点从回收站恢复时，恢复其全部附件。 */
    public void restoreForMilestone(Long milestoneId) {
        attachmentMapper.update(null, new LambdaUpdateWrapper<Attachment>()
                .eq(Attachment::getMilestoneId, milestoneId)
                .set(Attachment::getDeletedAt, null));
    }

    private Attachment requireAttachment(Long id) {
        Attachment attachment = attachmentMapper.selectById(id);
        if (attachment == null || attachment.getDeletedAt() != null) {
            throw BizException.notFound("附件不存在");
        }
        return attachment;
    }

    private Map<Long, User> loadUsers(Set<Long> ids) {
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
    }

    private String sanitizeFileName(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            throw BizException.badRequest("文件名不能为空");
        }
        String base;
        try {
            base = Paths.get(fileName).getFileName().toString();
        } catch (InvalidPathException ex) {
            base = fileName.replaceAll("[\\\\/]", "_");
        }
        base = base.replaceAll("\\p{Cntrl}", "_").trim();
        if (base.isEmpty() || ".".equals(base) || "..".equals(base)) {
            base = "file";
        }
        if (base.length() > 200) {
            int dot = base.lastIndexOf('.');
            String ext = dot > 0 ? base.substring(dot) : "";
            base = base.substring(0, 200 - ext.length()) + ext;
        }
        return base;
    }

    private String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private String sha256(MultipartFile file) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = file.getInputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}
