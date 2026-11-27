package com.sunnysuperman.mountain.web.view;

import java.util.Map;
import java.util.function.Function;

import org.springframework.web.servlet.view.AbstractView;

import com.sunnysuperman.mountain.lang.utils.Jsons;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class JsonView extends AbstractView {
    private final Object content;
    private final Function<Object, String> serializer;

    public JsonView(Object content) {
        this(content, Jsons::write);
    }

    public JsonView(Object content, Function<Object, String> serializer) {
        this.content = content;
        this.serializer = serializer;
    }

    @Override
    protected void renderMergedOutputModel(Map<String, Object> model, HttpServletRequest request,
            HttpServletResponse response) throws Exception {
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-cache");
        response.getWriter().write(serializer.apply(content));
    }
}
