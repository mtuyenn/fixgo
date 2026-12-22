package com.fixgo.controller;

import com.fixgo.service.CatalogService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet("/services")
public class ServiceServlet extends HttpServlet {
    private final CatalogService catalogService = new CatalogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        CatalogService.CatalogPage page;
        try {
            page = catalogService.search(request.getParameter("categoryId"), request.getParameter("group"),
                    request.getParameter("q"));
        } catch (IllegalArgumentException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        if (page == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        request.setAttribute("catalogFilters", page.filters());
        request.setAttribute("catalogCards", page.cards());
        request.setAttribute("activeCategoryId", page.categoryId());
        request.setAttribute("activeGroup", page.group());
        request.setAttribute("additionalGroup", page.additionalGroup());
        request.setAttribute("catalogQuery", page.query());
        request.getRequestDispatcher("/services.jsp").forward(request, response);
    }
}
