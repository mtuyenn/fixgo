package com.fixgo.controller;

import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.entity.catalog.ServiceCategory;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.List;

@WebServlet("/services")
public class ServiceServlet extends HttpServlet {
    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String categoryId = request.getParameter("categoryId");
        List<ServiceCategory> categories;

        if (categoryId == null) {
            categories = categoryDAO.findAllWithServices();
        } else {
            Long id;
            try {
                id = Long.valueOf(categoryId);
            } catch (NumberFormatException e) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }

            ServiceCategory category = categoryDAO.findByIdWithServices(id);
            if (category == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            categories = List.of(category);
        }

        request.setAttribute("categories", categories);
        request.getRequestDispatcher("/services.jsp").forward(request, response);
    }
}
