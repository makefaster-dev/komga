package org.gotson.komga.infrastructure.web

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletRequestWrapper
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.Resource
import org.springframework.http.CacheControl
import org.springframework.http.HttpHeaders
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import org.springframework.web.servlet.mvc.WebContentInterceptor
import org.springframework.web.servlet.resource.EncodedResourceResolver
import org.springframework.web.servlet.resource.ResourceResolverChain
import java.util.concurrent.TimeUnit

@Configuration
class WebMvcConfiguration : WebMvcConfigurer {
  override fun addResourceHandlers(registry: ResourceHandlerRegistry) {
    if (!registry.hasMappingForPattern("/webjars/**")) {
      registry
        .addResourceHandler("/webjars/**")
        .addResourceLocations("classpath:/META-INF/resources/webjars/")
    }

    if (!registry.hasMappingForPattern("/swagger-ui.html**")) {
      registry
        .addResourceHandler("/swagger-ui.html**")
        .addResourceLocations("classpath:/META-INF/resources/")
    }

    registry
      .addResourceHandler(
        "/index.html",
        "/index-next.html",
        "/favicon.ico",
        "/favicon-16x16.png",
        "/favicon-32x32.png",
        "/mstile-144x144.png",
        "/apple-touch-icon.png",
        "/apple-touch-icon-180x180.png",
        "/android-chrome-192x192.png",
        "/android-chrome-512x512.png",
        "/manifest.json",
        "/layers.css",
      ).addResourceLocations("classpath:public/")
      .setCacheControl(CacheControl.noStore())
      .resourceChain(true)
      .addResolver(DensestCodingEncodedResourceResolver())

    listOf("css", "fonts", "img", "js", "assets")
      .forEach {
        registry
          .addResourceHandler("/$it/**")
          .addResourceLocations("classpath:public/$it/")
          .setCacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic())
          .resourceChain(true)
          .addResolver(DensestCodingEncodedResourceResolver())
      }
  }

  /**
   * [EncodedResourceResolver] picks the first coding in the client's
   * Accept-Encoding order, and browsers list gzip before br. Reordering the
   * negotiated codings makes the densest codec win whenever the client
   * accepts it and a precompressed sibling exists.
   */
  private class DensestCodingEncodedResourceResolver : EncodedResourceResolver() {
    override fun resolveResourceInternal(
      request: HttpServletRequest?,
      requestPath: String,
      locations: MutableList<out Resource>,
      chain: ResourceResolverChain,
    ): Resource? {
      val wrapped =
        request?.let {
          object : HttpServletRequestWrapper(it) {
            override fun getHeader(name: String): String? {
              val value = super.getHeader(name)
              if (value != null && HttpHeaders.ACCEPT_ENCODING.equals(name, ignoreCase = true)) {
                return value
                  .split(',')
                  .map(String::trim)
                  .sortedByDescending { coding -> coding.substringBefore(';') == "br" }
                  .joinToString(", ")
              }
              return value
            }
          }
        }
      return super.resolveResourceInternal(wrapped, requestPath, locations, chain)
    }
  }

  override fun addInterceptors(registry: InterceptorRegistry) {
    registry.addInterceptor(
      WebContentInterceptor().apply {
        addCacheMapping(
          cachePrivate,
          "/api/**",
          "/opds/**",
        )
        // short freshness window for the app shell document, so a quick
        // revisit can reuse the cached document without a server round trip
        addCacheMapping(
          CacheControl.maxAge(5, TimeUnit.MINUTES).cachePrivate(),
          "/",
          "/next",
        )
      },
    )
  }

  override fun addArgumentResolvers(resolvers: MutableList<HandlerMethodArgumentResolver>) {
    resolvers.add(AuthorsHandlerMethodArgumentResolver())
    resolvers.add(DelimitedPairHandlerMethodArgumentResolver())
  }
}
