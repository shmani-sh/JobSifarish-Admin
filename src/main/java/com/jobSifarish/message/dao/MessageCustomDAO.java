package com.jobSifarish.message.dao;

import java.util.List;

import com.jobSifarish.message.dto.UserChatDTO;

public interface MessageCustomDAO {

	public List<UserChatDTO> getChatHistory(Long userId, String searchText, int pageNo, int pageSize);

	public long getChatHistoryCount(Long userId, String searchText);
}
