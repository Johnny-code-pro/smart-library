package com.library.service;

import com.library.entity.Book;

import java.util.List;

/**
 * 管理端图书管理业务接口（模块 D）。
 *
 * <p>只做业务校验与事务编排，SQL 全部交给 com.library.dao 完成。</p>
 */
public interface BookManageService {

    /** 分页检索（仅未删除），条件与 count 保持一致。 */
    List<Book> findPage(String keyword, String category, Integer status, int pageNo, int pageSize);

    /** 统计符合条件的图书数（仅未删除）。 */
    int count(String keyword, String category, Integer status);

    /** 分页检索已删除图书（回收站），条件与 countDeleted 保持一致。 */
    List<Book> findDeletedPage(String keyword, String category, Integer status, int pageNo, int pageSize);

    /** 统计已删除图书数（回收站）。 */
    int countDeleted(String keyword, String category, Integer status);

    /** 按主键取图书，不存在返回 null。 */
    Book getById(int bookId);

    /** 全部分类名称，供筛选下拉框使用。 */
    List<String> categories();

    /**
     * 新增或修改图书：bookId 为 0 走新增，否则走修改。
     * 内部校验必填项、ISBN 唯一性、册数关系、定价非负，并写操作日志。
     *
     * @param book       待保存图书
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作来源IP
     * @return 保存后的图书主键
     */
    int save(Book book, Integer operatorId, String ip);

    /**
     * 删除图书（软删除，置 deleted=1），记录保留在库中，可通过 restore 撤销删除。
     *
     * @param bookId     图书ID
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作来源IP
     */
    void delete(int bookId, Integer operatorId, String ip);

    /**
     * 撤销删除（恢复）：把软删除的图书置为正常状态。
     *
     * @param bookId     图书ID
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作来源IP
     */
    void restore(int bookId, Integer operatorId, String ip);

    /**
     * 上架 / 下架。
     *
     * @param bookId     图书ID
     * @param status     1-上架 0-下架
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作来源IP
     */
    void changeStatus(int bookId, int status, Integer operatorId, String ip);

    /**
     * 更新封面路径。
     *
     * @param bookId     图书ID
     * @param coverPath  相对路径，由 FileUploadUtil.saveCover 返回
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作来源IP
     */
    void updateCover(int bookId, String coverPath, Integer operatorId, String ip);

    /**
     * 增加藏量（A04）：总册数与可借册数同步增加 amount。
     *
     * @param bookId     图书ID
     * @param amount     新增册数，必须为正整数
     * @param remark     备注（如采购批次），可为空
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作来源IP
     */
    void increaseStock(int bookId, int amount, String remark, Integer operatorId, String ip);

    /**
     * 遗失登记（A04）：总册数与可借册数同步减少 amount。
     *
     * <p>只允许报损"可借中"的册，正在读者手上的册必须先归还才能报损，
     * 因此校验 amount 不超过当前可借册数，从根上保证可借数量不会为负。</p>
     *
     * @param bookId     图书ID
     * @param amount     遗失册数，必须为正整数
     * @param reason     遗失原因，可为空
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作来源IP
     */
    void registerLost(int bookId, int amount, String reason, Integer operatorId, String ip);

    /**
     * 损坏报损（A04）：总册数与可借册数同步减少 amount，语义与遗失登记一致。
     *
     * @param bookId     图书ID
     * @param amount     报损册数，必须为正整数
     * @param reason     损坏原因，可为空
     * @param operatorId 操作管理员ID，可为 null
     * @param ip         操作来源IP
     */
    void reportDamage(int bookId, int amount, String reason, Integer operatorId, String ip);
}