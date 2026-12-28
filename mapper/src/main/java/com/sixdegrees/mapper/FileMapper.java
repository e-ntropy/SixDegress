package com.sixdegrees.mapper;

import com.sixdegrees.entity.file.*;
import org.apache.ibatis.annotations.*;

import java.time.Instant;
import java.util.List;

public interface FileMapper {
    @Insert("INSERT INTO tb_file_basic (file_url,file_size,file_hash,file_status) " +
            "VALUES (#{fileUrl},#{fileSize},#{fileHash},0)")
    @Options(useGeneratedKeys = true, keyProperty = "fileId", keyColumn = "file_id")
    int insertBasic(FileBasic basic);

    @Insert("INSERT INTO tb_file_info (file_id,file_name,description,owner_id,permission,file_price) " +
            "VALUES (#{fileId},#{fileName},#{description},#{ownerId},#{permission},#{filePrice})")
    int insertInfo(FileInfo info);

    @Select("SELECT * FROM tb_file_basic WHERE file_hash=#{hash}")
    FileBasic findHash(String hash);

    @Select("SELECT * FROM tb_file_basic WHERE file_id=#{id}")
    FileBasic find(long id);

    @Select("SELECT * FROM tb_file_basic WHERE file_id=#{id} FOR UPDATE")
    FileBasic lock(long id);

    @Update("UPDATE tb_file_basic SET file_status=#{state},update_time=CURRENT_TIMESTAMP(6) " +
            "WHERE file_id=#{id} AND file_status=0")
    int finish(@Param("id") long id, @Param("state") int state);

    @Select("SELECT * FROM tb_file_basic WHERE file_status=0 AND update_time < #{before} " +
            "ORDER BY update_time LIMIT 100")
    List<FileBasic> stale(Instant before);

    @Update("UPDATE tb_file_info SET file_name=#{fileName},description=#{description}," +
            "permission=#{permission},file_price=#{filePrice},update_time=CURRENT_TIMESTAMP(6) " +
            "WHERE file_id=#{fileId} AND owner_id=#{ownerId}")
    int updateInfo(FileInfo info);

    @Insert("INSERT INTO tb_file_delete(file_id,file_url) VALUES(#{fileId},#{fileUrl})")
    int snapshot(FileBasic basic);

    @Delete("DELETE FROM tb_file_info WHERE file_id=#{id}")
    int deleteInfo(long id);

    @Delete("DELETE FROM tb_file_basic WHERE file_id=#{id}")
    int deleteBasic(long id);

    FileAccessRecord access(@Param("id") long id, @Param("viewerId") long viewerId);
    FileRecord details(@Param("id") long id);
    List<FileRecord> search(FileFilter filter);
}
