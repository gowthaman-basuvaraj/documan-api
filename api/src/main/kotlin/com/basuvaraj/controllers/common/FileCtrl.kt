package com.basuvaraj.controllers.common

import io.javalin.http.BadRequestResponse
import io.javalin.http.Context
import io.javalin.openapi.*
import io.minio.MinioClient
import io.minio.UploadObjectArgs
import org.slf4j.LoggerFactory
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

data class FileUploadResponse(val url: String)
data class S3Cred(
    val url: String,
    val accessKey: String,
    val secretKey: String,
    val remoteUrl: String,
) {
    fun makeUrl(store: String): String {
        val x = url.replace("%store%", store)

        return x
    }
}

object FileCtrl {
    private val logger = LoggerFactory.getLogger("FileCtrl")
    private val minioClients = ConcurrentHashMap<String, MinioClient>()

    private fun minioClientBuilder(s3Cred: S3Cred, store: String) = MinioClient.builder()
        .endpoint(s3Cred.makeUrl(store))
        .credentials(s3Cred.accessKey, s3Cred.secretKey)
        .build()
        .apply {
            setTimeout(
                60 * 1000L,
                60 * 1000L,
                60 * 1000L
            )
        }


    private val e2eCred = S3Cred(
        "https://objectstore.e2enetworks.net",
        "PMTNFV4YUU9PG707TQRR", "PDVRTGWVQJSD5SK1RB7YCGIAETSCVZG4LCLBN2VK",
        "https://%store%.objectstore.e2enetworks.net/%name%"
    )

    private fun getKey(who: String) = if (who == "e2e") e2eCred else hetznerCred


    private val hetznerCred = S3Cred(
        "https://nbg1.your-objectstorage.com",
        "6LTKP9IZ90BNF3UM5WAO",
        "N8IF3rBjQoPlHBuZGNPwdjHV9yFKfP2n7AWcZmfh",
        "https://%store%.nbg1.your-objectstorage.com/%name%"
    )

    private fun minioClient(provider: String, store: String) = minioClients.computeIfAbsent(provider + store) {
        minioClientBuilder(getKey(provider), store)
    }

    private fun upload(f: InputStream, objStore: String, name: String, provider: String): String {
        val fn = File.createTempFile("save", name).apply {
            writeBytes(f.readAllBytes())
        }
        minioClient(provider, objStore).uploadObject(
            UploadObjectArgs.builder()
                .bucket(objStore)
                .`object`(name)
                .filename(fn.absolutePath)
                .build()
        )
        val remoteUrl = getKey(provider).remoteUrl.replace("%store%", objStore).replace("%name%", name)
        logger.warn("uploaded ${fn.absolutePath} to $remoteUrl")
        return remoteUrl

    }

    @OpenApi(
        summary = "Upload File",
        operationId = "uploadFile",
        path = "/api/tenant/document/upload",
        methods = [HttpMethod.POST],
        tags = ["Document"],
        requestBody = OpenApiRequestBody(
            content = [OpenApiContent(
                mimeType = "multipart/form-data", properties = [
                    OpenApiContentProperty(name = "file", type = "file")
                ]
            )]
        ),
        responses = [
            OpenApiResponse("400"),
            OpenApiResponse("200", content = [OpenApiContent(from = FileUploadResponse::class)])
        ]
    )
    fun uploadFile(it: Context) {
        val file = it.uploadedFile("file") ?: throw BadRequestResponse("file not uploaded")
        try {
            val url = upload(
                file.content(),
                "documan",
                file.filename()
                    .replace(Regex("[^0-9a-zA-Z_.-]"), "_")
                    .replace(Regex("_{2,}"), "_")
                    .trimStart('_'),
                "hetzner"
            )
            it.json(FileUploadResponse(url))
        } catch (e: Exception) {
            throw BadRequestResponse(e.message ?: "Exception in file Upload, Try Again")
        }
    }

}