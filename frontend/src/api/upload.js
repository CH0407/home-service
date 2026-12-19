import request from './request'

/**
 * 图片上传：仅支持 jpg / png / webp，单张不超过 2MB。
 * 返回 { url }，url 形如 /uploads/xxx.jpg，可直接写回业务接口。
 */
export function uploadImage(file) {
    const form = new FormData()
    form.append('file', file)
    return request.post('/uploads/image', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
    })
}

/** 证件与资质材料：保存到私有目录，返回短时签名预览地址。 */
export function uploadPrivateDocument(file) {
    const form = new FormData()
    form.append('file', file)
    return request.post('/v1/documents', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
    })
}

export function getPrivateDocumentAccessUrl(id) {
    return request.get(`/v1/documents/${id}/access-url`)
}
