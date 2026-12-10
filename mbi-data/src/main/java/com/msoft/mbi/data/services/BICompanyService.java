package com.msoft.mbi.data.services;

import com.msoft.mbi.model.BICompanyEntity;

public interface BICompanyService {

    int findCompanyIdByUserEmail(String email);

    public BICompanyEntity getCurrentUserCompany();

    public int getCurrentUserCompanyId();

}
