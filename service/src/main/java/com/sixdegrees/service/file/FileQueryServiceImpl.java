package com.sixdegrees.service.file;

import com.sixdegrees.entity.file.FileFilter;
import com.sixdegrees.repository.file.FileRepository;
import com.sixdegrees.sdk.request.FileSearchRequest;
import com.sixdegrees.sdk.response.FileInfoResponse;
import com.sixdegrees.sdk.service.FileQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FileQueryServiceImpl implements FileQueryService {
    private final FileAccessPolicy access;
    private final FileRepository files;

    @Override
    public List<FileInfoResponse> search(String account, FileSearchRequest query) {
        if (query.getMinPrice() != null && query.getMaxPrice() != null
                && query.getMinPrice().compareTo(query.getMaxPrice()) > 0) {
            throw new IllegalArgumentException("最高价格不能低于最低价格");
        }
        int limit = query.getPageSize() == null ? 10 : query.getPageSize();
        int page = query.getPageNum() == null ? 1 : query.getPageNum();
        FileFilter filter = FileFilter.builder()
                .viewerId(access.actor(account)).ownerId(query.getOwnerId())
                .fileStatus(query.getFileStatus()).permission(query.getPermission())
                .keyword(query.getKeyword()).minPrice(query.getMinPrice()).maxPrice(query.getMaxPrice())
                .limit(limit).offset((page - 1L) * limit).build();
        if (query.getFileStatus() != null && !filter.isMine()) {
            throw new IllegalArgumentException("fileStatus 仅支持查询自己的文件");
        }
        return files.search(filter).stream().map(FileMetadata::response).collect(Collectors.toList());
    }
}
