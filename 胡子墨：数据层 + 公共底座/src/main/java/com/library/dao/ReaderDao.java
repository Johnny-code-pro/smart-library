package com.library.dao;

import com.library.entity.Reader;

import java.util.List;

/**
 * 读者数据访问接口，对应表 reader。
 * 分页统一约定：pageNo 从 1 开始，pageSize 为每页条数。
 */
public interface ReaderDao {

    /** 按主键查询读者，查不到返回 null。 */
    Reader findById(int readerId);

    /** 按借书证号查询读者，查不到返回 null。 */
    Reader findByCardNo(String cardNo);

    /** 按登录名查询读者，用于登录校验，查不到返回 null。 */
    Reader findByUsername(String username);

    /**
     * 分页查询读者列表。
     *
     * @param keyword  关键字，匹配 card_no、username 或 real_name，可为 null
     * @param status   状态过滤，可为 null 表示不限
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数
     */
    List<Reader> findPage(String keyword, Integer status, int pageNo, int pageSize);

    /** 统计读者总数，条件与 findPage 保持一致。 */
    int count(String keyword, Integer status);

    /**
     * 分页查询读者（支持按学院筛选）。任务书 A05 要求「卡号/姓名/学院组合查询」，
     * 该方法为追加重载，原有 findPage 签名保持不变。
     *
     * @param keyword  关键字，匹配 card_no、username、real_name，可为 null
     * @param college  学院精确匹配，可为 null 表示不限
     * @param status   状态过滤，可为 null 表示不限
     * @param pageNo   页码，从 1 开始
     * @param pageSize 每页条数
     */
    default List<Reader> findPage(String keyword, String college, Integer status, int pageNo, int pageSize) {
        // 默认实现忽略学院条件，保证已有实现类（含成员C的自测桩）不因此编译失败。
        return findPage(keyword, status, pageNo, pageSize);
    }

    /** 统计读者总数，条件与三参 findPage 保持一致。 */
    default int count(String keyword, String college, Integer status) {
        // 默认实现忽略学院条件，保证向后兼容。
        return count(keyword, status);
    }

    /**
     * 查询全部学院名称（去重、按名称升序），供读者管理筛选下拉框使用。
     *
     * @return 学院名称列表；默认返回空列表，由 ReaderDaoImpl 覆盖为真实查询
     */
    default List<String> findAllColleges() {
        return new java.util.ArrayList<String>();
    }

    /** 新增读者，成功返回影响行数，并把自增主键回填到 reader.readerId。 */
    int insert(Reader reader);

    /** 按主键全字段更新（password 不参与更新，改密走 updatePassword）。 */
    int update(Reader reader);

    /** 修改密码，password 传入的应是已加密的 32 位 MD5。 */
    int updatePassword(int readerId, String password);

    /** 更新信用分，creditScore 由业务层算好后传入，本方法不做区间裁剪。 */
    int updateCreditScore(int readerId, int creditScore);

    /** 更新读者状态：1-正常 0-冻结。 */
    int updateStatus(int readerId, int status);

    /**
     * 更新读者头像路径。
     *
     * @param readerId 读者ID
     * @param avatar   头像相对路径，如 /static/img/avatar-male.png
     * @return 影响行数
     */
    default int updateAvatar(int readerId, String avatar) {
        // 默认空实现，保证自测桩等旧实现不因新增方法编译失败；真实实现见 ReaderDaoImpl
        return 0;
    }

    /** 按主键物理删除读者。 */
    int delete(int readerId);
}
