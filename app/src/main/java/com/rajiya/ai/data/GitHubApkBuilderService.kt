package com.rajiya.ai.data

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import java.io.FileOutputStream
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object GitHubApkBuilderService {

    private const val REPO = "lxariyan01608872287-dotcom/SagorAI-Updates"
    private const val WEB_STORE_REPO = "lxariyan01608872287-dotcom/SagorStore"
    private const val WEB_STORE_BASE_URL = "https://lxariyan01608872287-dotcom.github.io/SagorStore"
    private const val WORKFLOW_FILE = "build-custom-app.yml"

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()


    private const val CUSTOM_WORKFLOW_B64 = "bmFtZTogQnVpbGQgQ3VzdG9tIFVzZXIgQXBwIEFQSwoKb246CiAgd29ya2Zsb3dfZGlzcGF0Y2g6CiAgICBpbnB1dHM6CiAgICAgIGFwcF9uYW1lOgogICAgICAgIGRlc2NyaXB0aW9uOiAnRGlzcGxheSBuYW1lIG9mIHRoZSBjdXN0b20gYXBwJwogICAgICAgIHJlcXVpcmVkOiB0cnVlCiAgICAgICAgdHlwZTogc3RyaW5nCiAgICAgIGFwcF9zbHVnOgogICAgICAgIGRlc2NyaXB0aW9uOiAnVW5pcXVlIGFscGhhbnVtZXJpYyBzbHVnIGZvciBwYWNrYWdlIGFuZCBmb2xkZXInCiAgICAgICAgcmVxdWlyZWQ6IHRydWUKICAgICAgICB0eXBlOiBzdHJpbmcKICAgICAgbGljZW5zZV9rZXk6CiAgICAgICAgZGVzY3JpcHRpb246ICdDcmVhdG9yIGxpY2Vuc2Uga2V5IGZvciByZW1vdGUga2lsbC1zd2l0Y2gnCiAgICAgICAgcmVxdWlyZWQ6IGZhbHNlCiAgICAgICAgZGVmYXVsdDogJ09XTkVSJwogICAgICAgIHR5cGU6IHN0cmluZwoKcGVybWlzc2lvbnM6CiAgY29udGVudHM6IHdyaXRlCgpqb2JzOgogIGJ1aWxkX2N1c3RvbV9hcGs6CiAgICBydW5zLW9uOiB1YnVudHUtbGF0ZXN0CgogICAgc3RlcHM6CiAgICAgIC0gbmFtZTogQ2hlY2tvdXQgcmVwb3NpdG9yeQogICAgICAgIHVzZXM6IGFjdGlvbnMvY2hlY2tvdXRAdjQKCiAgICAgIC0gbmFtZTogU2V0IHVwIEpESyAxNwogICAgICAgIHVzZXM6IGFjdGlvbnMvc2V0dXAtamF2YUB2NAogICAgICAgIHdpdGg6CiAgICAgICAgICBqYXZhLXZlcnNpb246ICcxNycKICAgICAgICAgIGRpc3RyaWJ1dGlvbjogJ3RlbXVyaW4nCgogICAgICAtIG5hbWU6IFNldCB1cCBHcmFkbGUgOC43CiAgICAgICAgdXNlczogZ3JhZGxlL2FjdGlvbnMvc2V0dXAtZ3JhZGxlQHY0CiAgICAgICAgd2l0aDoKICAgICAgICAgIGdyYWRsZS12ZXJzaW9uOiAnOC43JwoKICAgICAgLSBuYW1lOiBHZW5lcmF0ZSBzdGFuZGFsb25lIEFuZHJvaWQgcHJvamVjdAogICAgICAgIGVudjoKICAgICAgICAgIEFQUF9OQU1FOiAke3sgaW5wdXRzLmFwcF9uYW1lIH19CiAgICAgICAgICBBUFBfU0xVRzogJHt7IGlucHV0cy5hcHBfc2x1ZyB9fQogICAgICAgICAgTElDRU5TRV9LRVk6ICR7eyBpbnB1dHMubGljZW5zZV9rZXkgfX0KICAgICAgICBydW46IHwKICAgICAgICAgIHB5dGhvbjMgLSA8PCAnUFlFT0YnCiAgICAgICAgICBpbXBvcnQgb3MsIHNodXRpbCwgeG1sLnNheC5zYXh1dGlscyBhcyBzYXgKCiAgICAgICAgICBhcHBfbmFtZSA9IG9zLmVudmlyb25bIkFQUF9OQU1FIl0uc3RyaXAoKSBvciAiU0FHT1IgQXBwIgogICAgICAgICAgc2x1ZyA9IG9zLmVudmlyb25bIkFQUF9TTFVHIl0uc3RyaXAoKQogICAgICAgICAgbGljX2tleSA9IChvcy5lbnZpcm9uLmdldCgiTElDRU5TRV9LRVkiKSBvciAiT1dORVIiKS5zdHJpcCgpIG9yICJPV05FUiIKCiAgICAgICAgICByb290ID0gImN1c3RvbV9idWlsZCIKICAgICAgICAgIGFwcF9kaXIgPSBvcy5wYXRoLmpvaW4ocm9vdCwgImFwcCIpCiAgICAgICAgICBzcmNfbWFpbiA9IG9zLnBhdGguam9pbihhcHBfZGlyLCAic3JjIiwgIm1haW4iKQogICAgICAgICAgamF2YV9kaXIgPSBvcy5wYXRoLmpvaW4oc3JjX21haW4sICJqYXZhIiwgImNvbSIsICJzYWdvciIsICJjdXN0b20iKQogICAgICAgICAgYXNzZXRzX2RpciA9IG9zLnBhdGguam9pbihzcmNfbWFpbiwgImFzc2V0cyIpCiAgICAgICAgICByZXNfZGlyID0gb3MucGF0aC5qb2luKHNyY19tYWluLCAicmVzIikKICAgICAgICAgIHZhbHVlc19kaXIgPSBvcy5wYXRoLmpvaW4ocmVzX2RpciwgInZhbHVlcyIpCgogICAgICAgICAgb3MubWFrZWRpcnMoamF2YV9kaXIsIGV4aXN0X29rPVRydWUpCiAgICAgICAgICBvcy5tYWtlZGlycyhhc3NldHNfZGlyLCBleGlzdF9vaz1UcnVlKQogICAgICAgICAgb3MubWFrZWRpcnModmFsdWVzX2RpciwgZXhpc3Rfb2s9VHJ1ZSkKCiAgICAgICAgICB3aXRoIG9wZW4ob3MucGF0aC5qb2luKHJvb3QsICJzZXR0aW5ncy5ncmFkbGUua3RzIiksICJ3IikgYXMgZjoKICAgICAgICAgICAgICBmLndyaXRlKCcnJ3BsdWdpbk1hbmFnZW1lbnQgewogICAgICAgICAgICAgIHJlcG9zaXRvcmllcyB7CiAgICAgICAgICAgICAgICAgIGdvb2dsZSgpCiAgICAgICAgICAgICAgICAgIG1hdmVuQ2VudHJhbCgpCiAgICAgICAgICAgICAgICAgIGdyYWRsZVBsdWdpblBvcnRhbCgpCiAgICAgICAgICAgICAgfQogICAgICAgICAgfQogICAgICAgICAgZGVwZW5kZW5jeVJlc29sdXRpb25NYW5hZ2VtZW50IHsKICAgICAgICAgICAgICByZXBvc2l0b3JpZXNNb2RlLnNldChSZXBvc2l0b3JpZXNNb2RlLkZBSUxfT05fUFJPSkVDVF9SRVBPUykKICAgICAgICAgICAgICByZXBvc2l0b3JpZXMgewogICAgICAgICAgICAgICAgICBnb29nbGUoKQogICAgICAgICAgICAgICAgICBtYXZlbkNlbnRyYWwoKQogICAgICAgICAgICAgIH0KICAgICAgICAgIH0KICAgICAgICAgIHJvb3RQcm9qZWN0Lm5hbWUgPSAiU2Fnb3JDdXN0b21BcHAiCiAgICAgICAgICBpbmNsdWRlKCI6YXBwIikKICAgICAgICAgICcnJykKCiAgICAgICAgICB3aXRoIG9wZW4ob3MucGF0aC5qb2luKHJvb3QsICJidWlsZC5ncmFkbGUua3RzIiksICJ3IikgYXMgZjoKICAgICAgICAgICAgICBmLndyaXRlKCcnJ3BsdWdpbnMgewogICAgICAgICAgICAgIGlkKCJjb20uYW5kcm9pZC5hcHBsaWNhdGlvbiIpIHZlcnNpb24gIjguNS4yIiBhcHBseSBmYWxzZQogICAgICAgICAgICAgIGlkKCJvcmcuamV0YnJhaW5zLmtvdGxpbi5hbmRyb2lkIikgdmVyc2lvbiAiMS45LjI0IiBhcHBseSBmYWxzZQogICAgICAgICAgfQogICAgICAgICAgJycnKQoKICAgICAgICAgIHdpdGggb3Blbihvcy5wYXRoLmpvaW4ocm9vdCwgImdyYWRsZS5wcm9wZXJ0aWVzIiksICJ3IikgYXMgZjoKICAgICAgICAgICAgICBmLndyaXRlKCJvcmcuZ3JhZGxlLmp2bWFyZ3M9LVhteDIwNDhtIC1EZmlsZS5lbmNvZGluZz1VVEYtOFxuYW5kcm9pZC51c2VBbmRyb2lkWD10cnVlXG4iKQoKICAgICAgICAgIHdpdGggb3Blbihvcy5wYXRoLmpvaW4oYXBwX2RpciwgImJ1aWxkLmdyYWRsZS5rdHMiKSwgInciKSBhcyBmOgogICAgICAgICAgICAgIGYud3JpdGUoZicnJ3BsdWdpbnMge3sKICAgICAgICAgICAgICBpZCgiY29tLmFuZHJvaWQuYXBwbGljYXRpb24iKQogICAgICAgICAgICAgIGlkKCJvcmcuamV0YnJhaW5zLmtvdGxpbi5hbmRyb2lkIikKICAgICAgICAgIH19CgogICAgICAgICAgYW5kcm9pZCB7ewogICAgICAgICAgICAgIG5hbWVzcGFjZSA9ICJjb20uc2Fnb3IuY3VzdG9tIgogICAgICAgICAgICAgIGNvbXBpbGVTZGsgPSAzNAoKICAgICAgICAgICAgICBkZWZhdWx0Q29uZmlnIHt7CiAgICAgICAgICAgICAgICAgIGFwcGxpY2F0aW9uSWQgPSAiY29tLnNhZ29yLmFwcC57c2x1Z30iCiAgICAgICAgICAgICAgICAgIG1pblNkayA9IDI2CiAgICAgICAgICAgICAgICAgIHRhcmdldFNkayA9IDM0CiAgICAgICAgICAgICAgICAgIHZlcnNpb25Db2RlID0gMQogICAgICAgICAgICAgICAgICB2ZXJzaW9uTmFtZSA9ICIxLjAiCiAgICAgICAgICAgICAgfX0KCiAgICAgICAgICAgICAgYnVpbGRUeXBlcyB7ewogICAgICAgICAgICAgICAgICByZWxlYXNlIHt7CiAgICAgICAgICAgICAgICAgICAgICBpc01pbmlmeUVuYWJsZWQgPSBmYWxzZQogICAgICAgICAgICAgICAgICB9fQogICAgICAgICAgICAgIH19CgogICAgICAgICAgICAgIGNvbXBpbGVPcHRpb25zIHt7CiAgICAgICAgICAgICAgICAgIHNvdXJjZUNvbXBhdGliaWxpdHkgPSBKYXZhVmVyc2lvbi5WRVJTSU9OXzE3CiAgICAgICAgICAgICAgICAgIHRhcmdldENvbXBhdGliaWxpdHkgPSBKYXZhVmVyc2lvbi5WRVJTSU9OXzE3CiAgICAgICAgICAgICAgfX0KCiAgICAgICAgICAgICAga290bGluT3B0aW9ucyB7ewogICAgICAgICAgICAgICAgICBqdm1UYXJnZXQgPSAiMTciCiAgICAgICAgICAgICAgfX0KICAgICAgICAgIH19CiAgICAgICAgICAnJycpCgogICAgICAgICAgd2l0aCBvcGVuKG9zLnBhdGguam9pbihzcmNfbWFpbiwgIkFuZHJvaWRNYW5pZmVzdC54bWwiKSwgInciKSBhcyBmOgogICAgICAgICAgICAgIGYud3JpdGUoJycnPD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0idXRmLTgiPz4KICAgICAgICAgIDxtYW5pZmVzdCB4bWxuczphbmRyb2lkPSJodHRwOi8vc2NoZW1hcy5hbmRyb2lkLmNvbS9hcGsvcmVzL2FuZHJvaWQiPgogICAgICAgICAgICAgIDx1c2VzLXBlcm1pc3Npb24gYW5kcm9pZDpuYW1lPSJhbmRyb2lkLnBlcm1pc3Npb24uSU5URVJORVQiIC8+CiAgICAgICAgICAgICAgPHVzZXMtcGVybWlzc2lvbiBhbmRyb2lkOm5hbWU9ImFuZHJvaWQucGVybWlzc2lvbi5SRUNPUkRfQVVESU8iIC8+CiAgICAgICAgICAgICAgPGFwcGxpY2F0aW9uCiAgICAgICAgICAgICAgICAgIGFuZHJvaWQ6YWxsb3dCYWNrdXA9InRydWUiCiAgICAgICAgICAgICAgICAgIGFuZHJvaWQ6aWNvbj0iQG1pcG1hcC9pY19sYXVuY2hlciIKICAgICAgICAgICAgICAgICAgYW5kcm9pZDpsYWJlbD0iQHN0cmluZy9hcHBfbmFtZSIKICAgICAgICAgICAgICAgICAgYW5kcm9pZDpzdXBwb3J0c1J0bD0idHJ1ZSIKICAgICAgICAgICAgICAgICAgYW5kcm9pZDp1c2VzQ2xlYXJ0ZXh0VHJhZmZpYz0idHJ1ZSIKICAgICAgICAgICAgICAgICAgYW5kcm9pZDp0aGVtZT0iQGFuZHJvaWQ6c3R5bGUvVGhlbWUuRGV2aWNlRGVmYXVsdC5Ob0FjdGlvbkJhciI+CiAgICAgICAgICAgICAgICAgIDxhY3Rpdml0eQogICAgICAgICAgICAgICAgICAgICAgYW5kcm9pZDpuYW1lPSIuTWFpbkFjdGl2aXR5IgogICAgICAgICAgICAgICAgICAgICAgYW5kcm9pZDpleHBvcnRlZD0idHJ1ZSIKICAgICAgICAgICAgICAgICAgICAgIGFuZHJvaWQ6Y29uZmlnQ2hhbmdlcz0ib3JpZW50YXRpb258c2NyZWVuU2l6ZXxrZXlib2FyZEhpZGRlbiI+CiAgICAgICAgICAgICAgICAgICAgICA8aW50ZW50LWZpbHRlcj4KICAgICAgICAgICAgICAgICAgICAgICAgICA8YWN0aW9uIGFuZHJvaWQ6bmFtZT0iYW5kcm9pZC5pbnRlbnQuYWN0aW9uLk1BSU4iIC8+CiAgICAgICAgICAgICAgICAgICAgICAgICAgPGNhdGVnb3J5IGFuZHJvaWQ6bmFtZT0iYW5kcm9pZC5pbnRlbnQuY2F0ZWdvcnkuTEFVTkNIRVIiIC8+CiAgICAgICAgICAgICAgICAgICAgICA8L2ludGVudC1maWx0ZXI+CiAgICAgICAgICAgICAgICAgIDwvYWN0aXZpdHk+CiAgICAgICAgICAgICAgPC9hcHBsaWNhdGlvbj4KICAgICAgICAgIDwvbWFuaWZlc3Q+CiAgICAgICAgICAnJycpCgogICAgICAgICAgZXNjYXBlZF9uYW1lID0gc2F4LmVzY2FwZShhcHBfbmFtZSkKICAgICAgICAgIHdpdGggb3Blbihvcy5wYXRoLmpvaW4odmFsdWVzX2RpciwgInN0cmluZ3MueG1sIiksICJ3IikgYXMgZjoKICAgICAgICAgICAgICBmLndyaXRlKGYnJyc8P3htbCB2ZXJzaW9uPSIxLjAiIGVuY29kaW5nPSJ1dGYtOCI/PgogICAgICAgICAgPHJlc291cmNlcz4KICAgICAgICAgICAgICA8c3RyaW5nIG5hbWU9ImFwcF9uYW1lIj57ZXNjYXBlZF9uYW1lfTwvc3RyaW5nPgogICAgICAgICAgPC9yZXNvdXJjZXM+CiAgICAgICAgICAnJycpCgogICAgICAgICAgIyBDb3B5IGxhdW5jaGVyIGljb25zIGZyb20gbWFpbiByZXBvIG9yIGNyZWF0ZSBmYWxsYmFjayB2ZWN0b3IgaWNvbiBmb3IgbWVtYmVyIHJlcG9zCiAgICAgICAgICByZXBvX3JlcyA9IG9zLnBhdGguam9pbigiYXBwIiwgInNyYyIsICJtYWluIiwgInJlcyIpCiAgICAgICAgICBoYXNfbWlwbWFwID0gb3MucGF0aC5leGlzdHMob3MucGF0aC5qb2luKHJlcG9fcmVzLCAibWlwbWFwLW1kcGkiKSkKICAgICAgICAgIGlmIGhhc19taXBtYXA6CiAgICAgICAgICAgICAgZm9yIGZvbGRlciBpbiBbIm1pcG1hcC1tZHBpIiwgIm1pcG1hcC1oZHBpIiwgIm1pcG1hcC14aGRwaSIsICJtaXBtYXAteHhoZHBpIiwgIm1pcG1hcC14eHhoZHBpIiwgIm1pcG1hcC1hbnlkcGktdjI2IiwgImRyYXdhYmxlLW5vZHBpIl06CiAgICAgICAgICAgICAgICAgIHNyY19zdWIgPSBvcy5wYXRoLmpvaW4ocmVwb19yZXMsIGZvbGRlcikKICAgICAgICAgICAgICAgICAgaWYgb3MucGF0aC5leGlzdHMoc3JjX3N1Yik6CiAgICAgICAgICAgICAgICAgICAgICBzaHV0aWwuY29weXRyZWUoc3JjX3N1Yiwgb3MucGF0aC5qb2luKHJlc19kaXIsIGZvbGRlciksIGRpcnNfZXhpc3Rfb2s9VHJ1ZSkKICAgICAgICAgICAgICBiZ194bWwgPSBvcy5wYXRoLmpvaW4ocmVwb19yZXMsICJ2YWx1ZXMiLCAiaWNfbGF1bmNoZXJfYmcueG1sIikKICAgICAgICAgICAgICBpZiBvcy5wYXRoLmV4aXN0cyhiZ194bWwpOgogICAgICAgICAgICAgICAgICBzaHV0aWwuY29weTIoYmdfeG1sLCBvcy5wYXRoLmpvaW4odmFsdWVzX2RpciwgImljX2xhdW5jaGVyX2JnLnhtbCIpKQogICAgICAgICAgZWxzZToKICAgICAgICAgICAgICBtaXBtYXBfYW55ID0gb3MucGF0aC5qb2luKHJlc19kaXIsICJtaXBtYXAtYW55ZHBpLXYyNiIpCiAgICAgICAgICAgICAgZHJhd2FibGVfZGlyID0gb3MucGF0aC5qb2luKHJlc19kaXIsICJkcmF3YWJsZSIpCiAgICAgICAgICAgICAgb3MubWFrZWRpcnMobWlwbWFwX2FueSwgZXhpc3Rfb2s9VHJ1ZSkKICAgICAgICAgICAgICBvcy5tYWtlZGlycyhkcmF3YWJsZV9kaXIsIGV4aXN0X29rPVRydWUpCiAgICAgICAgICAgICAgd2l0aCBvcGVuKG9zLnBhdGguam9pbihkcmF3YWJsZV9kaXIsICJpY19zYWdvcl9mZy54bWwiKSwgInciKSBhcyBpY2Y6CiAgICAgICAgICAgICAgICAgIGljZi53cml0ZSgiIiI8dmVjdG9yIHhtbG5zOmFuZHJvaWQ9Imh0dHA6Ly9zY2hlbWFzLmFuZHJvaWQuY29tL2Fway9yZXMvYW5kcm9pZCIKICAgIGFuZHJvaWQ6d2lkdGg9IjEwOGRwIiBhbmRyb2lkOmhlaWdodD0iMTA4ZHAiIGFuZHJvaWQ6dmlld3BvcnRXaWR0aD0iMTA4IiBhbmRyb2lkOnZpZXdwb3J0SGVpZ2h0PSIxMDgiPgogICAgPHBhdGggYW5kcm9pZDpmaWxsQ29sb3I9IiMwNTBBMTQiIGFuZHJvaWQ6cGF0aERhdGE9Ik0wLDBoMTA4djEwOGgtMTA4eiIvPgogICAgPHBhdGggYW5kcm9pZDpmaWxsQ29sb3I9IiMwMEU1RkYiIGFuZHJvaWQ6cGF0aERhdGE9Ik01NCwyNGEzMCwzMCAwIDEsMCAwLDYwYTMwLDMwIDAgMSwwIDAsLTYwek01NCwzNGEyMCwyMCAwIDEsMSAwLDQwYTIwLDIwIDAgMSwxIDAsLTQweiIvPgogICAgPHBhdGggYW5kcm9pZDpmaWxsQ29sb3I9IiMzOEJERjgiIGFuZHJvaWQ6cGF0aERhdGE9Ik01NCw0MmExMiwxMiAwIDEsMCAwLDI0YTEyLDEyIDAgMSwwIDAsLTI0eiIvPgo8L3ZlY3Rvcj4iIiIpCiAgICAgICAgICAgICAgd2l0aCBvcGVuKG9zLnBhdGguam9pbihtaXBtYXBfYW55LCAiaWNfbGF1bmNoZXIueG1sIiksICJ3IikgYXMgaWNtOgogICAgICAgICAgICAgICAgICBpY20ud3JpdGUoIiIiPD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0idXRmLTgiPz4KPGFkYXB0aXZlLWljb24geG1sbnM6YW5kcm9pZD0iaHR0cDovL3NjaGVtYXMuYW5kcm9pZC5jb20vYXBrL3Jlcy9hbmRyb2lkIj4KICAgIDxiYWNrZ3JvdW5kIGFuZHJvaWQ6ZHJhd2FibGU9IkBkcmF3YWJsZS9pY19zYWdvcl9mZyIvPgogICAgPGZvcmVncm91bmQgYW5kcm9pZDpkcmF3YWJsZT0iQGRyYXdhYmxlL2ljX3NhZ29yX2ZnIi8+CjwvYWRhcHRpdmUtaWNvbj4iIiIpCgogICAgICAgICAgIyBDb3B5IGdlbmVyYXRlZCBIVE1MCiAgICAgICAgICBzaHV0aWwuY29weTIob3MucGF0aC5qb2luKCJjdXN0b21fYXBwcyIsIHNsdWcsICJpbmRleC5odG1sIiksIG9zLnBhdGguam9pbihhc3NldHNfZGlyLCAiaW5kZXguaHRtbCIpKQoKICAgICAgICAgIHdpdGggb3Blbihvcy5wYXRoLmpvaW4oamF2YV9kaXIsICJNYWluQWN0aXZpdHkua3QiKSwgInciKSBhcyBmOgogICAgICAgICAgICAgIGYud3JpdGUoZicnJ3BhY2thZ2UgY29tLnNhZ29yLmN1c3RvbQoKICAgICAgICAgIGltcG9ydCBhbmRyb2lkLmFubm90YXRpb24uU3VwcHJlc3NMaW50CiAgICAgICAgICBpbXBvcnQgYW5kcm9pZC5hcHAuQWN0aXZpdHkKICAgICAgICAgIGltcG9ydCBhbmRyb2lkLmFwcC5Eb3dubG9hZE1hbmFnZXIKICAgICAgICAgIGltcG9ydCBhbmRyb2lkLmNvbnRlbnQuQ29udGV4dAogICAgICAgICAgaW1wb3J0IGFuZHJvaWQuY29udGVudC5JbnRlbnQKICAgICAgICAgIGltcG9ydCBhbmRyb2lkLmdyYXBoaWNzLkNvbG9yCiAgICAgICAgICBpbXBvcnQgYW5kcm9pZC5uZXQuVXJpCiAgICAgICAgICBpbXBvcnQgYW5kcm9pZC5vcy5CdW5kbGUKICAgICAgICAgIGltcG9ydCBhbmRyb2lkLm9zLkVudmlyb25tZW50CiAgICAgICAgICBpbXBvcnQgYW5kcm9pZC5vcy5IYW5kbGVyCiAgICAgICAgICBpbXBvcnQgYW5kcm9pZC5vcy5Mb29wZXIKICAgICAgICAgIGltcG9ydCBhbmRyb2lkLnZpZXcuR3Jhdml0eQogICAgICAgICAgaW1wb3J0IGFuZHJvaWQudmlldy5WaWV3CiAgICAgICAgICBpbXBvcnQgYW5kcm9pZC53ZWJraXQuUGVybWlzc2lvblJlcXVlc3QKICAgICAgICAgIGltcG9ydCBhbmRyb2lkLndlYmtpdC5VUkxVdGlsCiAgICAgICAgICBpbXBvcnQgYW5kcm9pZC53ZWJraXQuVmFsdWVDYWxsYmFjawogICAgICAgICAgaW1wb3J0IGFuZHJvaWQud2Via2l0LldlYkNocm9tZUNsaWVudAogICAgICAgICAgaW1wb3J0IGFuZHJvaWQud2Via2l0LldlYlZpZXcKICAgICAgICAgIGltcG9ydCBhbmRyb2lkLndlYmtpdC5XZWJWaWV3Q2xpZW50CiAgICAgICAgICBpbXBvcnQgYW5kcm9pZC53aWRnZXQuRnJhbWVMYXlvdXQKICAgICAgICAgIGltcG9ydCBhbmRyb2lkLndpZGdldC5UZXh0VmlldwogICAgICAgICAgaW1wb3J0IGFuZHJvaWQud2lkZ2V0LlRvYXN0CiAgICAgICAgICBpbXBvcnQgb3JnLmpzb24uSlNPTk9iamVjdAogICAgICAgICAgaW1wb3J0IGphdmEubmV0LlVSTAogICAgICAgICAgaW1wb3J0IGphdmF4Lm5ldC5zc2wuSHR0cHNVUkxDb25uZWN0aW9uCgogICAgICAgICAgY2xhc3MgTWFpbkFjdGl2aXR5IDogQWN0aXZpdHkoKSB7CiAgICAgICAgICAgICAgcHJpdmF0ZSBsYXRlaW5pdCB2YXIgd2ViVmlldzogV2ViVmlldwogICAgICAgICAgICAgIHByaXZhdGUgbGF0ZWluaXQgdmFyIGxvY2tCYW5uZXI6IFRleHRWaWV3CiAgICAgICAgICAgICAgcHJpdmF0ZSB2YWwgY3JlYXRvcktleSA9ICJ7bGljX2tleX0iCiAgICAgICAgICAgICAgcHJpdmF0ZSB2YWwgbGljZW5zZXNVcmwgPSAiaHR0cHM6Ly9yYXcuZ2l0aHVidXNlcmNvbnRlbnQuY29tL2x4YXJpeWFuMDE2MDg4NzIyODctZG90Y29tL1NhZ29yQUktVXBkYXRlcy9tYWluL2xpY2Vuc2VzLmpzb24iCiAgICAgICAgICAgICAgcHJpdmF0ZSB2YWwgaGFuZGxlciA9IEhhbmRsZXIoTG9vcGVyLmdldE1haW5Mb29wZXIoKSkKICAgICAgICAgICAgICBwcml2YXRlIHZhciBmaWxlUGF0aENhbGxiYWNrOiBWYWx1ZUNhbGxiYWNrPEFycmF5PFVyaT4+PyA9IG51bGwKICAgICAgICAgICAgICBwcml2YXRlIHZhbCBGSUxFX0NIT09TRVJfUkVRVUVTVF9DT0RFID0gMTAwMQoKICAgICAgICAgICAgICBwcml2YXRlIHZhbCBjaGVja1J1bm5hYmxlID0gb2JqZWN0IDogUnVubmFibGUgewogICAgICAgICAgICAgICAgICBvdmVycmlkZSBmdW4gcnVuKCkgewogICAgICAgICAgICAgICAgICAgICAgdmVyaWZ5TGljZW5zZVJlbW90ZSgpCiAgICAgICAgICAgICAgICAgICAgICBoYW5kbGVyLnBvc3REZWxheWVkKHRoaXMsIDMwXzAwMEwpCiAgICAgICAgICAgICAgICAgIH0KICAgICAgICAgICAgICB9CgogICAgICAgICAgICAgIHByaXZhdGUgZnVuIGFwcGx5TG9ja1N0YXRlKGxvY2tlZDogQm9vbGVhbiwgcmVhc29uOiBTdHJpbmcpIHsKICAgICAgICAgICAgICAgICAgcnVuT25VaVRocmVhZCB7CiAgICAgICAgICAgICAgICAgICAgICBpZiAobG9ja2VkKSB7CiAgICAgICAgICAgICAgICAgICAgICAgICAgd2ViVmlldy52aXNpYmlsaXR5ID0gVmlldy5HT05FCiAgICAgICAgICAgICAgICAgICAgICAgICAgbG9ja0Jhbm5lci50ZXh0ID0gIvCflJIgQWNjZXNzIExvY2tlZCBieSBTQUdPUiBBSVxuXG4kcmVhc29uIgogICAgICAgICAgICAgICAgICAgICAgICAgIGxvY2tCYW5uZXIudmlzaWJpbGl0eSA9IFZpZXcuVklTSUJMRQogICAgICAgICAgICAgICAgICAgICAgfSBlbHNlIHsKICAgICAgICAgICAgICAgICAgICAgICAgICBsb2NrQmFubmVyLnZpc2liaWxpdHkgPSBWaWV3LkdPTkUKICAgICAgICAgICAgICAgICAgICAgICAgICB3ZWJWaWV3LnZpc2liaWxpdHkgPSBWaWV3LlZJU0lCTEUKICAgICAgICAgICAgICAgICAgICAgIH0KICAgICAgICAgICAgICAgICAgfQogICAgICAgICAgICAgIH0KCiAgICAgICAgICAgICAgcHJpdmF0ZSBmdW4gdmVyaWZ5TGljZW5zZVJlbW90ZSgpIHsKICAgICAgICAgICAgICAgICAgaWYgKGNyZWF0b3JLZXkuZXF1YWxzKCJPV05FUiIsIGlnbm9yZUNhc2UgPSB0cnVlKSkgewogICAgICAgICAgICAgICAgICAgICAgYXBwbHlMb2NrU3RhdGUoZmFsc2UsICIiKQogICAgICAgICAgICAgICAgICAgICAgcmV0dXJuCiAgICAgICAgICAgICAgICAgIH0KICAgICAgICAgICAgICAgICAgaWYgKGNyZWF0b3JLZXkuZXF1YWxzKCJGUkVFX1RSSUFMIiwgaWdub3JlQ2FzZSA9IHRydWUpKSB7CiAgICAgICAgICAgICAgICAgICAgICBhcHBseUxvY2tTdGF0ZSh0cnVlLCAi4Kar4KeN4Kaw4Ka/IOCmn+CnjeCmsOCmvuCnn+CmvuCmsuCnhyDgpqzgpr7gpqjgpr7gpqjgp4sg4KaF4KeN4Kav4Ka+4Kaq4KWkIOCmheCmqOCngeCmruCni+CmpuCmv+CmpCBWSVAgTGljZW5zZSBLZXkg4Kaq4KeN4Kaw4Kef4KeL4Kac4Kao4KWkIikKICAgICAgICAgICAgICAgICAgICAgIHJldHVybgogICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgICAgIFRocmVhZCB7CiAgICAgICAgICAgICAgICAgICAgICB2YWwgcHJlZnMgPSBnZXRTaGFyZWRQcmVmZXJlbmNlcygic2Fnb3JfZ3VhcmQiLCBDb250ZXh0Lk1PREVfUFJJVkFURSkKICAgICAgICAgICAgICAgICAgICAgIHRyeSB7CiAgICAgICAgICAgICAgICAgICAgICAgICAgdmFsIGNvbm4gPSAoVVJMKCIkbGljZW5zZXNVcmw/dD0ke3tTeXN0ZW0uY3VycmVudFRpbWVNaWxsaXMoKX19Iikub3BlbkNvbm5lY3Rpb24oKSBhcyBIdHRwc1VSTENvbm5lY3Rpb24pLmFwcGx5IHsKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgcmVxdWVzdE1ldGhvZCA9ICJHRVQiCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIGNvbm5lY3RUaW1lb3V0ID0gODAwMAogICAgICAgICAgICAgICAgICAgICAgICAgICAgICByZWFkVGltZW91dCA9IDgwMDAKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgc2V0UmVxdWVzdFByb3BlcnR5KCJDYWNoZS1Db250cm9sIiwgIm5vLWNhY2hlIikKICAgICAgICAgICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgICAgICAgICAgICAgaWYgKGNvbm4ucmVzcG9uc2VDb2RlIGluIDIwMC4uMjk5KSB7CiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIHZhbCBib2R5ID0gY29ubi5pbnB1dFN0cmVhbS5idWZmZXJlZFJlYWRlcigpLnVzZSB7IGl0LnJlYWRUZXh0KCkgfQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICB2YWwgYXJyID0gSlNPTk9iamVjdChib2R5KS5vcHRKU09OQXJyYXkoImxpY2Vuc2VzIikKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgdmFyIGZvdW5kID0gZmFsc2UKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgdmFyIGFjdGl2ZSA9IGZhbHNlCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIHZhciBleHBpcmVkID0gZmFsc2UKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgaWYgKGFyciAhPSBudWxsKSB7CiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICBmb3IgKGkgaW4gMCB1bnRpbCBhcnIubGVuZ3RoKCkpIHsKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICB2YWwgbyA9IGFyci5vcHRKU09OT2JqZWN0KGkpID86IGNvbnRpbnVlCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgaWYgKG8ub3B0U3RyaW5nKCJrZXkiLCAiIikuZXF1YWxzKGNyZWF0b3JLZXksIGlnbm9yZUNhc2UgPSB0cnVlKSkgewogICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICBmb3VuZCA9IHRydWUKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgYWN0aXZlID0gby5vcHRCb29sZWFuKCJhY3RpdmUiLCB0cnVlKQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICB2YWwgZXhwID0gby5vcHRMb25nKCJleHBpcmVzQXQiLCAwTCkKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgaWYgKGV4cCA+IDBMICYmIGV4cCA8PSBTeXN0ZW0uY3VycmVudFRpbWVNaWxsaXMoKSkgZXhwaXJlZCA9IHRydWUKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgYnJlYWsKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIH0KICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgdmFsIGxvY2tlZCA9ICFmb3VuZCB8fCAhYWN0aXZlIHx8IGV4cGlyZWQKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgcHJlZnMuZWRpdCgpLnB1dEJvb2xlYW4oImxvY2tlZCIsIGxvY2tlZCkuYXBwbHkoKQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICB2YWwgbXNnID0gd2hlbiB7CiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAhZm91bmQgLT4gIuCmj+CmhyDgpoXgp43gpq/gpr7gpqrgp4fgprAg4Kay4Ka+4KaH4Ka44KeH4Kao4KeN4Ka4IOCmleCngCDgpqHgpr/gprLgpr/gpp8g4KaV4Kaw4Ka+IOCmueCnn+Cnh+Cmm+Cnh+ClpCIKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIGV4cGlyZWQgLT4gIuCmsuCmvuCmh+CmuOCnh+CmqOCnjeCmuOCnh+CmsCDgpq7gp4fgp5/gpr7gpqYg4Ka24KeH4Ka3IOCmueCnn+CnhyDgppfgp4fgppvgp4fgpaQiCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAhYWN0aXZlIC0+ICJPd25lciDgppXgprDgp43gpqTgp4PgppUg4KaP4KaHIOCmheCnjeCmr+CmvuCmquCmn+CmvyDgprLgppUg4KaV4Kaw4Ka+IOCmueCnn+Cnh+Cmm+Cnh+ClpCIKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIGVsc2UgLT4gIiIKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgfQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICBhcHBseUxvY2tTdGF0ZShsb2NrZWQsIG1zZykKICAgICAgICAgICAgICAgICAgICAgICAgICB9IGVsc2UgewogICAgICAgICAgICAgICAgICAgICAgICAgICAgICBpZiAocHJlZnMuZ2V0Qm9vbGVhbigibG9ja2VkIiwgZmFsc2UpKSB7CiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICBhcHBseUxvY2tTdGF0ZSh0cnVlLCAiT3duZXIg4KaV4Kaw4KeN4Kak4KeD4KaVIOCmj+CmhyDgpoXgp43gpq/gpr7gpqrgpp/gpr8g4Kay4KaVIOCmleCmsOCmviDgprngp5/gp4fgppvgp4fgpaQiKQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgICAgICAgICAgICAgfQogICAgICAgICAgICAgICAgICAgICAgICAgIGNvbm4uZGlzY29ubmVjdCgpCiAgICAgICAgICAgICAgICAgICAgICB9IGNhdGNoIChfOiBFeGNlcHRpb24pIHsKICAgICAgICAgICAgICAgICAgICAgICAgICBpZiAocHJlZnMuZ2V0Qm9vbGVhbigibG9ja2VkIiwgZmFsc2UpKSB7CiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIGFwcGx5TG9ja1N0YXRlKHRydWUsICJPd25lciDgppXgprDgp43gpqTgp4PgppUg4KaP4KaHIOCmheCnjeCmr+CmvuCmquCmn+CmvyDgprLgppUg4KaV4Kaw4Ka+IOCmueCnn+Cnh+Cmm+Cnh+ClpCIpCiAgICAgICAgICAgICAgICAgICAgICAgICAgfQogICAgICAgICAgICAgICAgICAgICAgfQogICAgICAgICAgICAgICAgICB9LnN0YXJ0KCkKICAgICAgICAgICAgICB9CgogICAgICAgICAgICAgIEBTdXBwcmVzc0xpbnQoIlNldEphdmFTY3JpcHRFbmFibGVkIikKICAgICAgICAgICAgICBvdmVycmlkZSBmdW4gb25DcmVhdGUoc2F2ZWRJbnN0YW5jZVN0YXRlOiBCdW5kbGU/KSB7CiAgICAgICAgICAgICAgICAgIHN1cGVyLm9uQ3JlYXRlKHNhdmVkSW5zdGFuY2VTdGF0ZSkKICAgICAgICAgICAgICAgICAgd2luZG93LnN0YXR1c0JhckNvbG9yID0gQ29sb3IucGFyc2VDb2xvcigiIzA1MEExNCIpCiAgICAgICAgICAgICAgICAgIHdpbmRvdy5uYXZpZ2F0aW9uQmFyQ29sb3IgPSBDb2xvci5wYXJzZUNvbG9yKCIjMDUwQTE0IikKICAgICAgICAgICAgICAgICAgdmFsIHJvb3RMYXlvdXQgPSBGcmFtZUxheW91dCh0aGlzKQogICAgICAgICAgICAgICAgICB3ZWJWaWV3ID0gV2ViVmlldyh0aGlzKS5hcHBseSB7CiAgICAgICAgICAgICAgICAgICAgICBzZXRCYWNrZ3JvdW5kQ29sb3IoQ29sb3IucGFyc2VDb2xvcigiIzA1MEExNCIpKQogICAgICAgICAgICAgICAgICAgICAgc2V0dGluZ3MuamF2YVNjcmlwdEVuYWJsZWQgPSB0cnVlCiAgICAgICAgICAgICAgICAgICAgICBzZXR0aW5ncy5kb21TdG9yYWdlRW5hYmxlZCA9IHRydWUKICAgICAgICAgICAgICAgICAgICAgIHNldHRpbmdzLmFsbG93RmlsZUFjY2VzcyA9IHRydWUKICAgICAgICAgICAgICAgICAgICAgIHNldHRpbmdzLmRhdGFiYXNlRW5hYmxlZCA9IHRydWUKICAgICAgICAgICAgICAgICAgICAgIHdlYlZpZXdDbGllbnQgPSBXZWJWaWV3Q2xpZW50KCkKICAgICAgICAgICAgICAgICAgICAgIHdlYkNocm9tZUNsaWVudCA9IG9iamVjdCA6IFdlYkNocm9tZUNsaWVudCgpIHsKICAgICAgICAgICAgICAgICAgICAgICAgICBvdmVycmlkZSBmdW4gb25QZXJtaXNzaW9uUmVxdWVzdChyZXF1ZXN0OiBQZXJtaXNzaW9uUmVxdWVzdD8pIHsKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgcmVxdWVzdD8uZ3JhbnQocmVxdWVzdC5yZXNvdXJjZXMpCiAgICAgICAgICAgICAgICAgICAgICAgICAgfQogICAgICAgICAgICAgICAgICAgICAgICAgIG92ZXJyaWRlIGZ1biBvblNob3dGaWxlQ2hvb3NlcigKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgd2ViVmlldzogV2ViVmlldz8sCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIGZpbGVQYXRoQ2FsbGJhY2s6IFZhbHVlQ2FsbGJhY2s8QXJyYXk8VXJpPj4/LAogICAgICAgICAgICAgICAgICAgICAgICAgICAgICBmaWxlQ2hvb3NlclBhcmFtczogRmlsZUNob29zZXJQYXJhbXM/CiAgICAgICAgICAgICAgICAgICAgICAgICAgKTogQm9vbGVhbiB7CiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIHRoaXNATWFpbkFjdGl2aXR5LmZpbGVQYXRoQ2FsbGJhY2s/Lm9uUmVjZWl2ZVZhbHVlKG51bGwpCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIHRoaXNATWFpbkFjdGl2aXR5LmZpbGVQYXRoQ2FsbGJhY2sgPSBmaWxlUGF0aENhbGxiYWNrCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIHJldHVybiB0cnkgewogICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgdmFsIGludGVudCA9IGZpbGVDaG9vc2VyUGFyYW1zPy5jcmVhdGVJbnRlbnQoKQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgID86IEludGVudChJbnRlbnQuQUNUSU9OX0dFVF9DT05URU5UKS5hcHBseSB7CiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIGFkZENhdGVnb3J5KEludGVudC5DQVRFR09SWV9PUEVOQUJMRSkKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgdHlwZSA9ICIqLyoiCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgfQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgc3RhcnRBY3Rpdml0eUZvclJlc3VsdChpbnRlbnQsIEZJTEVfQ0hPT1NFUl9SRVFVRVNUX0NPREUpCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICB0cnVlCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIH0gY2F0Y2ggKGU6IEV4Y2VwdGlvbikgewogICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgdGhpc0BNYWluQWN0aXZpdHkuZmlsZVBhdGhDYWxsYmFjayA9IG51bGwKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIGZhbHNlCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIH0KICAgICAgICAgICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgICAgICAgICBzZXREb3dubG9hZExpc3RlbmVyIHsgdXJsLCB1c2VyQWdlbnQsIGNvbnRlbnREaXNwb3NpdGlvbiwgbWltZVR5cGUsIF8gLT4KICAgICAgICAgICAgICAgICAgICAgICAgICB0cnkgewogICAgICAgICAgICAgICAgICAgICAgICAgICAgICB2YWwgcmVxdWVzdCA9IERvd25sb2FkTWFuYWdlci5SZXF1ZXN0KFVyaS5wYXJzZSh1cmwpKQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICB2YWwgZmlsZU5hbWUgPSBVUkxVdGlsLmd1ZXNzRmlsZU5hbWUodXJsLCBjb250ZW50RGlzcG9zaXRpb24sIG1pbWVUeXBlKQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICByZXF1ZXN0LnNldE1pbWVUeXBlKG1pbWVUeXBlKQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICByZXF1ZXN0LmFkZFJlcXVlc3RIZWFkZXIoIlVzZXItQWdlbnQiLCB1c2VyQWdlbnQpCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIHJlcXVlc3Quc2V0VGl0bGUoZmlsZU5hbWUpCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIHJlcXVlc3Quc2V0RGVzY3JpcHRpb24oIkRvd25sb2FkaW5nIGZpbGUuLi4iKQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICByZXF1ZXN0LnNldE5vdGlmaWNhdGlvblZpc2liaWxpdHkoRG93bmxvYWRNYW5hZ2VyLlJlcXVlc3QuVklTSUJJTElUWV9WSVNJQkxFX05PVElGWV9DT01QTEVURUQpCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIHJlcXVlc3Quc2V0RGVzdGluYXRpb25JbkV4dGVybmFsUHVibGljRGlyKEVudmlyb25tZW50LkRJUkVDVE9SWV9ET1dOTE9BRFMsIGZpbGVOYW1lKQogICAgICAgICAgICAgICAgICAgICAgICAgICAgICB2YWwgZG0gPSBnZXRTeXN0ZW1TZXJ2aWNlKENvbnRleHQuRE9XTkxPQURfU0VSVklDRSkgYXMgRG93bmxvYWRNYW5hZ2VyCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIGRtLmVucXVldWUocmVxdWVzdCkKICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgVG9hc3QubWFrZVRleHQodGhpc0BNYWluQWN0aXZpdHksICJEb3dubG9hZGluZyAkZmlsZU5hbWUuLi4iLCBUb2FzdC5MRU5HVEhfU0hPUlQpLnNob3coKQogICAgICAgICAgICAgICAgICAgICAgICAgIH0gY2F0Y2ggKGU6IEV4Y2VwdGlvbikgewogICAgICAgICAgICAgICAgICAgICAgICAgICAgICB0cnkgewogICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgc3RhcnRBY3Rpdml0eShJbnRlbnQoSW50ZW50LkFDVElPTl9WSUVXLCBVcmkucGFyc2UodXJsKSkpCiAgICAgICAgICAgICAgICAgICAgICAgICAgICAgIH0gY2F0Y2ggKF86IEV4Y2VwdGlvbikge30KICAgICAgICAgICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgICAgICAgICBsb2FkVXJsKCJmaWxlOi8vL2FuZHJvaWRfYXNzZXQvaW5kZXguaHRtbCIpCiAgICAgICAgICAgICAgICAgIH0KICAgICAgICAgICAgICAgICAgbG9ja0Jhbm5lciA9IFRleHRWaWV3KHRoaXMpLmFwcGx5IHsKICAgICAgICAgICAgICAgICAgICAgIHNldEJhY2tncm91bmRDb2xvcihDb2xvci5wYXJzZUNvbG9yKCIjMDMwNjBFIikpCiAgICAgICAgICAgICAgICAgICAgICBzZXRUZXh0Q29sb3IoQ29sb3IucGFyc2VDb2xvcigiI0ZGNkU2RSIpKQogICAgICAgICAgICAgICAgICAgICAgdGV4dFNpemUgPSAxOGYKICAgICAgICAgICAgICAgICAgICAgIGdyYXZpdHkgPSBHcmF2aXR5LkNFTlRFUgogICAgICAgICAgICAgICAgICAgICAgc2V0UGFkZGluZyg0OCwgNDgsIDQ4LCA0OCkKICAgICAgICAgICAgICAgICAgICAgIHZpc2liaWxpdHkgPSBWaWV3LkdPTkUKICAgICAgICAgICAgICAgICAgfQogICAgICAgICAgICAgICAgICByb290TGF5b3V0LmFkZFZpZXcod2ViVmlldykKICAgICAgICAgICAgICAgICAgcm9vdExheW91dC5hZGRWaWV3KGxvY2tCYW5uZXIpCiAgICAgICAgICAgICAgICAgIHNldENvbnRlbnRWaWV3KHJvb3RMYXlvdXQpCiAgICAgICAgICAgICAgICAgIGhhbmRsZXIucG9zdChjaGVja1J1bm5hYmxlKQogICAgICAgICAgICAgIH0KCiAgICAgICAgICAgICAgb3ZlcnJpZGUgZnVuIG9uRGVzdHJveSgpIHsKICAgICAgICAgICAgICAgICAgaGFuZGxlci5yZW1vdmVDYWxsYmFja3MoY2hlY2tSdW5uYWJsZSkKICAgICAgICAgICAgICAgICAgc3VwZXIub25EZXN0cm95KCkKICAgICAgICAgICAgICB9CgogICAgICAgICAgICAgIEBEZXByZWNhdGVkKCJEZXByZWNhdGVkIGluIEphdmEiKQogICAgICAgICAgICAgIG92ZXJyaWRlIGZ1biBvbkFjdGl2aXR5UmVzdWx0KHJlcXVlc3RDb2RlOiBJbnQsIHJlc3VsdENvZGU6IEludCwgZGF0YTogSW50ZW50PykgewogICAgICAgICAgICAgICAgICBpZiAocmVxdWVzdENvZGUgPT0gRklMRV9DSE9PU0VSX1JFUVVFU1RfQ09ERSkgewogICAgICAgICAgICAgICAgICAgICAgdmFsIHJlc3VsdHMgPSBXZWJDaHJvbWVDbGllbnQuRmlsZUNob29zZXJQYXJhbXMucGFyc2VSZXN1bHQocmVzdWx0Q29kZSwgZGF0YSkKICAgICAgICAgICAgICAgICAgICAgIGZpbGVQYXRoQ2FsbGJhY2s/Lm9uUmVjZWl2ZVZhbHVlKHJlc3VsdHMpCiAgICAgICAgICAgICAgICAgICAgICBmaWxlUGF0aENhbGxiYWNrID0gbnVsbAogICAgICAgICAgICAgICAgICB9IGVsc2UgewogICAgICAgICAgICAgICAgICAgICAgQFN1cHByZXNzKCJERVBSRUNBVElPTiIpCiAgICAgICAgICAgICAgICAgICAgICBzdXBlci5vbkFjdGl2aXR5UmVzdWx0KHJlcXVlc3RDb2RlLCByZXN1bHRDb2RlLCBkYXRhKQogICAgICAgICAgICAgICAgICB9CiAgICAgICAgICAgICAgfQoKICAgICAgICAgICAgICBARGVwcmVjYXRlZCgiRGVwcmVjYXRlZCBpbiBKYXZhIikKICAgICAgICAgICAgICBvdmVycmlkZSBmdW4gb25CYWNrUHJlc3NlZCgpIHsKICAgICAgICAgICAgICAgICAgaWYgKDo6d2ViVmlldy5pc0luaXRpYWxpemVkICYmIHdlYlZpZXcuY2FuR29CYWNrKCkpIHsKICAgICAgICAgICAgICAgICAgICAgIHdlYlZpZXcuZ29CYWNrKCkKICAgICAgICAgICAgICAgICAgfSBlbHNlIHsKICAgICAgICAgICAgICAgICAgICAgIEBTdXBwcmVzcygiREVQUkVDQVRJT04iKQogICAgICAgICAgICAgICAgICAgICAgc3VwZXIub25CYWNrUHJlc3NlZCgpCiAgICAgICAgICAgICAgICAgIH0KICAgICAgICAgICAgICB9CiAgICAgICAgICB9CiAgICAgICAgICAnJycpCiAgICAgICAgICBQWUVPRgoKICAgICAgLSBuYW1lOiBCdWlsZCBDdXN0b20gQVBLCiAgICAgICAgd29ya2luZy1kaXJlY3Rvcnk6IGN1c3RvbV9idWlsZAogICAgICAgIHJ1bjogZ3JhZGxlIGFzc2VtYmxlRGVidWcgLS1uby1kYWVtb24KCiAgICAgIC0gbmFtZTogUHJlcGFyZSBBUEsgQXJ0aWZhY3QKICAgICAgICBlbnY6CiAgICAgICAgICBBUFBfU0xVRzogJHt7IGlucHV0cy5hcHBfc2x1ZyB9fQogICAgICAgIHJ1bjogY3AgY3VzdG9tX2J1aWxkL2FwcC9idWlsZC9vdXRwdXRzL2Fway9kZWJ1Zy9hcHAtZGVidWcuYXBrICIke0FQUF9TTFVHfS5hcGsiCgogICAgICAtIG5hbWU6IFB1Ymxpc2ggQ3VzdG9tIEFwcCBSZWxlYXNlCiAgICAgICAgdXNlczogc29mdHByb3BzL2FjdGlvbi1naC1yZWxlYXNlQHYyCiAgICAgICAgd2l0aDoKICAgICAgICAgIHRhZ19uYW1lOiBhcHAtJHt7IGlucHV0cy5hcHBfc2x1ZyB9fQogICAgICAgICAgbmFtZTogIiR7eyBpbnB1dHMuYXBwX25hbWUgfX0iCiAgICAgICAgICBmaWxlczogJHt7IGlucHV0cy5hcHBfc2x1ZyB9fS5hcGsKICAgICAgICAgIG1ha2VfbGF0ZXN0OiBmYWxzZQo="

    private fun ensureWorkflowInCustomRepo(activeRepo: String, token: String): String? {
        if (activeRepo.equals(REPO, ignoreCase = true)) return null
        val wfUrl = "https://api.github.com/repos/$activeRepo/contents/.github/workflows/$WORKFLOW_FILE"
        val checkReq = Request.Builder()
            .url("$wfUrl?ref=main")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()
        client.newCall(checkReq).execute().use { resp ->
            if (resp.isSuccessful) return null
            if (resp.code != 404) {
                val err = resp.body?.string().orEmpty().take(150)
                return "Repo চেক ব্যর্থ (${resp.code}): $err"
            }
        }
        val putBody = JSONObject()
            .put("message", "Setup SAGOR Custom APK Builder workflow")
            .put("content", CUSTOM_WORKFLOW_B64)
            .put("branch", "main")
            .toString()
        val putReq = Request.Builder()
            .url(wfUrl)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .put(putBody.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(putReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                val err = resp.body?.string().orEmpty().take(160)
                return "অটো ওয়ার্কফ্লো সেটআপ ব্যর্থ (${resp.code}): $err"
            }
        }
        return null
    }

    private fun makeSlug(title: String): String {
        val clean = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(14)
            .ifBlank { "sagor" }
        val suffix = (System.currentTimeMillis() / 1000L).toString().takeLast(5)
        val base = if (clean.first().isLetter()) clean else "app_$clean"
        return "${base}_$suffix"
    }

    suspend fun buildAndDownloadApk(
        context: Context,
        token: String,
        appTitle: String,
        htmlFilePath: String,
        targetRepo: String = REPO,
        licenseKey: String = "OWNER",
        onProgress: (String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val activeRepo = targetRepo.trim().ifBlank { REPO }
        val activeKey = licenseKey.trim().ifBlank { "FREE_TRIAL" }
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) {
            return@withContext Result.failure(
                Exception("GitHub Token সেট করা নেই। নিচে বা Settings-এ Token সেভ করুন।")
            )
        }
        val htmlFile = File(htmlFilePath)
        if (!htmlFile.exists()) {
            return@withContext Result.failure(Exception("HTML সোর্স ফাইল পাওয়া যায়নি।"))
        }

        val slug = makeSlug(appTitle)
        val htmlB64 = Base64.encodeToString(htmlFile.readBytes(), Base64.NO_WRAP)

        // Step 0: Auto-setup workflow if using member's own repo
        if (!activeRepo.equals(REPO, ignoreCase = true)) {
            onProgress("0/4 • মেম্বারের GitHub Repo প্রস্তুত করা হচ্ছে...")
            val wfErr = ensureWorkflowInCustomRepo(activeRepo, cleanToken)
            if (wfErr != null) {
                return@withContext Result.failure(Exception(wfErr))
            }
        }

        // Step 1: Commit custom_apps/<slug>/index.html
        onProgress("1/4 • কোড GitHub-এ আপলোড হচ্ছে...")
        val contentUrl = "https://api.github.com/repos/$activeRepo/contents/custom_apps/$slug/index.html"
        val putBody = JSONObject()
            .put("message", "Build custom app: $appTitle ($slug)")
            .put("content", htmlB64)
            .put("branch", "main")
            .toString()

        val putReq = Request.Builder()
            .url(contentUrl)
            .header("Authorization", "Bearer $cleanToken")
            .header("Accept", "application/vnd.github+json")
            .put(putBody.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(putReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                val err = resp.body?.string().orEmpty().take(180)
                return@withContext Result.failure(Exception("GitHub আপলোড ব্যর্থ (${resp.code}): $err"))
            }
        }

        // Step 2: Trigger workflow_dispatch
        onProgress("2/4 • ক্লাউড APK বিল্ড শুরু হচ্ছে...")
        val dispatchTime = System.currentTimeMillis()
        val dispatchUrl = "https://api.github.com/repos/$activeRepo/actions/workflows/$WORKFLOW_FILE/dispatches"
        val dispatchBody = JSONObject()
            .put("ref", "main")
            .put(
                "inputs",
                JSONObject()
                    .put("app_name", appTitle.take(40))
                    .put("app_slug", slug)
                    .put("license_key", activeKey)
            )
            .toString()

        val dispatchReq = Request.Builder()
            .url(dispatchUrl)
            .header("Authorization", "Bearer $cleanToken")
            .header("Accept", "application/vnd.github+json")
            .post(dispatchBody.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(dispatchReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                val err = resp.body?.string().orEmpty().take(180)
                return@withContext Result.failure(Exception("Workflow চালু ব্যর্থ (${resp.code}): Token-এ 'workflow' পারমিশন আছে তো? $err"))
            }
        }

        // Step 3: Poll workflow run status
        onProgress("3/4 • সার্ভার APK কম্পাইল করছে (প্রায় ১ মিনিট)...")
        var runId: Long? = null
        var conclusion = ""
        val runsUrl = "https://api.github.com/repos/$activeRepo/actions/workflows/$WORKFLOW_FILE/runs?per_page=5"

        for (attempt in 1..48) {
            delay(5_000L)
            val runsReq = Request.Builder()
                .url(runsUrl)
                .header("Authorization", "Bearer $cleanToken")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()

            client.newCall(runsReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val bodyStr = resp.body?.string().orEmpty()
                    val runs = JSONObject(bodyStr).optJSONArray("workflow_runs")
                    if (runs != null && runs.length() > 0) {
                        for (i in 0 until runs.length()) {
                            val r = runs.optJSONObject(i) ?: continue
                            val id = r.optLong("id", 0L)
                            val status = r.optString("status")
                            val conc = r.optString("conclusion")
                            val createdIso = r.optString("created_at")
                            val createdMs = parseIsoTime(createdIso)
                            if (runId == null && createdMs >= dispatchTime - 20_000L) {
                                runId = id
                            }
                            if (runId == id) {
                                onProgress("3/4 • বিল্ড চলছে: $status (${attempt * 5}s)...")
                                if (status == "completed") {
                                    conclusion = conc
                                }
                                break
                            }
                        }
                    }
                }
            }
            if (conclusion.isNotEmpty()) break
        }

        if (conclusion != "success") {
            return@withContext Result.failure(
                Exception(
                    if (conclusion.isEmpty()) "বিল্ড সময়সীমা শেষ হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
                    else "APK বিল্ড ব্যর্থ হয়েছে ($conclusion)।"
                )
            )
        }

        // Step 4: Download APK from GitHub Release
        onProgress("4/4 • তৈরি হওয়া APK ডাউনলোড হচ্ছে...")
        val releaseUrl = "https://api.github.com/repos/$activeRepo/releases/tags/app-$slug"
        var assetApiUrl = ""
        var browserUrl = ""

        val relReq = Request.Builder()
            .url(releaseUrl)
            .header("Authorization", "Bearer $cleanToken")
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()

        client.newCall(relReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val relObj = JSONObject(resp.body?.string().orEmpty())
                val assets = relObj.optJSONArray("assets")
                if (assets != null && assets.length() > 0) {
                    val asset = assets.optJSONObject(0)
                    assetApiUrl = asset?.optString("url").orEmpty()
                    browserUrl = asset?.optString("browser_download_url").orEmpty()
                }
            }
        }

        val downloadTarget = assetApiUrl.ifBlank { browserUrl }
        if (downloadTarget.isBlank()) {
            return@withContext Result.failure(Exception("রিলিজ APK লিংক পাওয়া যায়নি।"))
        }

        val dlReqBuilder = Request.Builder()
            .url(downloadTarget)
            .header("Authorization", "Bearer $cleanToken")
        if (assetApiUrl.isNotBlank()) {
            dlReqBuilder.header("Accept", "application/octet-stream")
        }

        val outFile = File(context.cacheDir, "$slug.apk")
        client.newCall(dlReqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                return@withContext Result.failure(Exception("APK ডাউনলোড ব্যর্থ (${resp.code})"))
            }
            resp.body?.byteStream()?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }

        if (!outFile.exists() || outFile.length() < 50_000L) {
            return@withContext Result.failure(Exception("ডাউনলোড করা APK ফাইলটি অসম্পূর্ণ।"))
        }

        Result.success(outFile)
    }

    private fun parseIsoTime(iso: String): Long {
        return try {
            java.time.Instant.parse(iso).toEpochMilli()
        } catch (_: Exception) {
            0L
        }
    }

    suspend fun publishWebApp(
        token: String,
        appTitle: String,
        htmlFilePath: String,
        onProgress: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) {
            return@withContext Result.failure(
                Exception("GitHub Token সেট করা নেই। নিচে বা Settings-এ Token সেভ করুন।")
            )
        }
        val htmlFile = File(htmlFilePath)
        if (!htmlFile.exists()) {
            return@withContext Result.failure(Exception("HTML সোর্স ফাইল পাওয়া যায়নি।"))
        }

        val slug = makeSlug(appTitle)
        val htmlB64 = Base64.encodeToString(htmlFile.readBytes(), Base64.NO_WRAP)
        onProgress("🌐 GitHub Pages-এ ওয়েবসাইট পাবলিশ হচ্ছে...")
        val contentUrl = "https://api.github.com/repos/$WEB_STORE_REPO/contents/apps/$slug/index.html"
        val putBody = JSONObject()
            .put("message", "Publish web app: $appTitle ($slug)")
            .put("content", htmlB64)
            .put("branch", "main")
            .toString()

        val putReq = Request.Builder()
            .url(contentUrl)
            .header("Authorization", "Bearer $cleanToken")
            .header("Accept", "application/vnd.github+json")
            .put(putBody.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(putReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                val err = resp.body?.string().orEmpty().take(180)
                return@withContext Result.failure(Exception("Web পাবলিশ ব্যর্থ (${resp.code}): $err"))
            }
        }
        Result.success("$WEB_STORE_BASE_URL/apps/$slug/")
    }

    fun installApk(context: Context, apkFile: File) {
        if (!apkFile.exists()) {
            Toast.makeText(context, "APK ফাইল পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(
                context,
                "প্রথমে 'Allow from this source' অন করে আবার Install চাপুন",
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    fun exportApkToDownloads(context: Context, appTitle: String, apkFile: File): Pair<Boolean, String> {
        if (!apkFile.exists()) return false to "APK ফাইল পাওয়া যায়নি।"
        val cleanName = appTitle.replace(Regex("[^a-zA-Z0-9_-]+"), "_").trim('_').ifBlank { "SagorApp" }
        val fileName = "${cleanName}_${System.currentTimeMillis() / 1000}.apk"
        return try {
            val bytes = apkFile.readBytes()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false to "Downloads-এ ফাইল তৈরি করা যায়নি।"
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                true to "Downloads/$fileName সেভ হয়েছে!"
            } else {
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                FileOutputStream(File(dir, fileName)).use { it.write(bytes) }
                true to "Downloads/$fileName সেভ হয়েছে!"
            }
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "APK সেভ ব্যর্থ হয়েছে।")
        }
    }

    fun shareApk(context: Context, appTitle: String, apkFile: File) {
        if (!apkFile.exists()) {
            Toast.makeText(context, "APK ফাইল পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$appTitle.apk")
                putExtra(Intent.EXTRA_TEXT, "$appTitle — Built with SAGOR AI")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, "Share APK").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            Toast.makeText(context, e.localizedMessage ?: "Share failed", Toast.LENGTH_SHORT).show()
        }
    }
}
