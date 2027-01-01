package com.fixgo.controller;

import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.entity.catalog.ServiceCategory;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.List;

@WebServlet("")
public class HomeServlet extends HttpServlet {
    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        List<ServiceCategory> categories = categoryDAO.findAll();

        request.setAttribute("categories", categories);
        request.getRequestDispatcher("/WEB-INF/views/public/index.jsp").forward(request, response);
    }
}
