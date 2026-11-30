package com.github.tvbox.kt.ui.adapter

import java.util.ArrayList

/**
 * 选择弹窗回调协议。
 *
 * UI 已全部迁移到 Compose，保留该命名空间仅为兼容既有调用方的
 * `SelectDialogAdapter.SelectDialogInterface` 签名。
 */
object SelectDialogAdapter {
    interface SelectDialogInterface<T> {
        fun click(value: T, pos: Int)

        fun getDisplay(`val`: T): String
    }
}

/** 接口历史弹窗回调协议，供 Compose 版 ApiHistoryDialog 复用。 */
object ApiHistoryDialogAdapter {
    interface SelectDialogInterface {
        fun click(value: String)

        fun del(value: String, data: ArrayList<String>)
    }
}
