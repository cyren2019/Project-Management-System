package com.company.pms.attachment.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.OffsetDateTime;
import lombok.Data;

@Data
@TableName("attachments")
public class Attachment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long milestoneId;
    private String fileName;
    private String objectKey;
    private String contentType;
    private Long sizeBytes;
    private String sha256;
    private Long uploadedBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    /** 软删除时间；非空表示已随节点或单独删除进回收站。 */
    private OffsetDateTime deletedAt;
}
